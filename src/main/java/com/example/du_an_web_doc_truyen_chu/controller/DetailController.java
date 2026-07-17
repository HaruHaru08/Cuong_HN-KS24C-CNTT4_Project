package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.entity.Chapter;
import com.example.du_an_web_doc_truyen_chu.entity.Comment;
import com.example.du_an_web_doc_truyen_chu.entity.Genre;
import com.example.du_an_web_doc_truyen_chu.entity.Novel;
import com.example.du_an_web_doc_truyen_chu.entity.NovelDTO;
import com.example.du_an_web_doc_truyen_chu.repository.CommentLikeRepository;
import com.example.du_an_web_doc_truyen_chu.repository.CommentRepository;
import com.example.du_an_web_doc_truyen_chu.repository.NovelRepository;
import com.example.du_an_web_doc_truyen_chu.security.CustomUserDetails;
import com.example.du_an_web_doc_truyen_chu.service.BookmarkService;
import com.example.du_an_web_doc_truyen_chu.service.CommentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequiredArgsConstructor
public class DetailController {

    private final NovelRepository novelRepository;
    private final CommentRepository commentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final BookmarkService bookmarkService;
    private final CommentService commentService;

    @GetMapping("/novel/{id}")
    @Transactional(readOnly = true)
    public String detail(@PathVariable Long id,
                         @AuthenticationPrincipal CustomUserDetails userDetails,
                         Model model) {
        Optional<Novel> novelOpt = novelRepository.findById(id);
        if (novelOpt.isEmpty()) {
            return "redirect:/search";
        }
        Novel novelEntity = novelOpt.get();
        if (novelEntity.getStatus() != Novel.NovelStatus.ONGOING && novelEntity.getStatus() != Novel.NovelStatus.COMPLETED) {
            return "redirect:/search";
        }
        NovelDTO novel = mapToNovelDto(novelEntity);

        boolean isBookmarked = false;
        if (userDetails != null) {
            isBookmarked = bookmarkService.isBookmarked(userDetails.getId(), novelEntity.getId());
        }
        model.addAttribute("isBookmarked", isBookmarked);

        List<Chapter> publishedChapters = novelEntity.getChapters().stream()
                .filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                .sorted(java.util.Comparator.comparingInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()))
                .toList();

        List<Map<String, Object>> chapters = publishedChapters.stream()
                .map(ch -> mapOf(
                        "id", ch.getId(),
                        "number", ch.getChapterNumber(),
                        "title", ch.getTitle(),
                        "views", 0L,
                        "date", humanizeTime(ch.getUpdatedAt())
                ))
                .toList();

        Long firstChapterId = publishedChapters.isEmpty() ? null : publishedChapters.get(0).getId();

        List<Comment> allComments = commentRepository.findByNovelIdAndStatusOrderByCreatedAtDesc(
                novelEntity.getId(), Comment.CommentStatus.APPROVED);

        List<Map<String, Object>> rootComments = allComments.stream()
                .filter(c -> c.getParent() == null)
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(c -> toCommentMap(c, allComments, userDetails != null ? userDetails.getId() : null))
                .toList();

        List<NovelDTO> relatedNovels = novelRepository.findAll().stream()
                .filter(n -> !n.getId().equals(novelEntity.getId()))
                .filter(n -> n.getStatus() == Novel.NovelStatus.ONGOING || n.getStatus() == Novel.NovelStatus.COMPLETED)
                .filter(n -> n.getGenres().stream().map(Genre::getName).anyMatch(novel.getTags()::contains))
                .limit(4)
                .map(this::mapToNovelDto)
                .toList();

        double avgRating = allComments.stream().map(Comment::getRatingStars).filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue).average().orElse(4.5);

        model.addAttribute("novel", novel);
        model.addAttribute("novelId", novelEntity.getId());
        model.addAttribute("firstChapterId", firstChapterId);
        model.addAttribute("chapters", chapters);
        model.addAttribute("chapterCount", chapters.size());
        model.addAttribute("totalViews", novelEntity.getViewCount() == null ? 0L : novelEntity.getViewCount());
        model.addAttribute("relatedNovels", relatedNovels);
        model.addAttribute("comments", rootComments);
        model.addAttribute("commentCount", rootComments.size());
        model.addAttribute("roundedRating", (int) Math.round(avgRating));
        novel.setRating(avgRating);
        return "detail";
    }

    @PostMapping("/novel/{id}/bookmark")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> toggleBookmark(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Please login first"));
        }
        try {
            Map<String, Object> result = bookmarkService.toggleBookmark(userDetails.getId(), id);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/novel/{id}/comment")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> addComment(
            @PathVariable Long id,
            @RequestParam String content,
            @RequestParam(required = false) Integer rating,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Please login first"));
        }
        if (content == null || content.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Comment content is required"));
        }
        try {
            Comment comment = commentService.addComment(userDetails.getId(), id, content, rating);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Comment added successfully",
                    "commentId", comment.getId()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/novel/{id}/reply")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> addReply(
            @PathVariable Long id,
            @RequestParam Long parentId,
            @RequestParam String content,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Please login first"));
        }
        if (content == null || content.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Reply content is required"));
        }
        try {
            Comment reply = commentService.addReply(userDetails.getId(), id, parentId, content);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Reply added successfully",
                    "replyId", reply.getId()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    private NovelDTO mapToNovelDto(Novel novel) {
        int latestChapter = novel.getChapters().stream()
                .filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                .mapToInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber())
                .max().orElse(0);

        List<Comment> comments = commentRepository.findByNovelIdAndStatusOrderByCreatedAtDesc(
                novel.getId(), Comment.CommentStatus.APPROVED);
        double avgRating = comments.stream().map(Comment::getRatingStars).filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue).average().orElse(4.5);

        return NovelDTO.builder()
                .id(novel.getId())
                .title(novel.getTitle())
                .author(novel.getAuthor() != null ? novel.getAuthor().getUsername() : "Unknown")
                .coverUrl(novel.getCoverUrl())
                .description(novel.getSummary())
                .tags(novel.getGenres().stream().map(Genre::getName).toList())
                .status(novel.getStatus() == Novel.NovelStatus.COMPLETED ? "Completed" : "Ongoing")
                .latestChapter("Chapter " + latestChapter)
                .viewCount(novel.getViewCount() == null ? 0L : novel.getViewCount())
                .rating(Math.round(avgRating * 10.0) / 10.0)
                .category(novel.getGenres().isEmpty() ? "Uncategorized" : novel.getGenres().get(0).getName())
                .build();
    }

    private Map<String, Object> toCommentMap(Comment comment, List<Comment> allComments, Long userId) {
        Map<String, Object> c = new LinkedHashMap<>();
        String rawUsername = comment.getUser() != null ? comment.getUser().getUsername() : "User";
        final String username = (rawUsername == null || rawUsername.isEmpty()) ? "User" : rawUsername;
        long likeCount = commentLikeRepository.countByCommentId(comment.getId());
        boolean liked = userId != null && commentLikeRepository.existsByUserIdAndCommentId(userId, comment.getId());
        c.put("id", comment.getId());
        c.put("user", username);
        c.put("avatar", username.substring(0, 1).toUpperCase());
        c.put("avatarColor", "6366f1");
        c.put("rating", comment.getRatingStars() == null ? 0 : comment.getRatingStars());
        c.put("text", comment.getContent());
        c.put("timestamp", humanizeTime(comment.getCreatedAt()));
        c.put("likes", likeCount);
        c.put("liked", liked);
        c.put("isTop", false);
        List<Map<String, Object>> replies = allComments.stream()
                .filter(r -> r.getParent() != null && r.getParent().getId().equals(comment.getId()))
                .map(r -> {
                    String replyUser = r.getUser() != null ? r.getUser().getUsername() : "User";
                    if (replyUser == null || replyUser.isEmpty()) replyUser = "User";
                    long replyLikes = commentLikeRepository.countByCommentId(r.getId());
                    boolean replyLiked = userId != null && commentLikeRepository.existsByUserIdAndCommentId(userId, r.getId());
                    return mapOf(
                            "id", r.getId(),
                            "user", replyUser,
                            "avatar", replyUser.substring(0, 1).toUpperCase(),
                            "avatarColor", "7c3aed",
                            "text", r.getContent(),
                            "timestamp", humanizeTime(r.getCreatedAt()),
                            "likes", replyLikes,
                            "liked", replyLiked,
                            "parentAuthor", username
                    );
                })
                .toList();
        c.put("replies", replies);
        return c;
    }

    private String humanizeTime(java.time.LocalDateTime dt) {
        if (dt == null) return "unknown";
        var d = java.time.Duration.between(dt, java.time.LocalDateTime.now());
        if (d.toDays() > 0) return d.toDays() + " days ago";
        if (d.toHours() > 0) return d.toHours() + " hours ago";
        if (d.toMinutes() > 0) return d.toMinutes() + " minutes ago";
        return "just now";
    }

    private Map<String, Object> mapOf(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
