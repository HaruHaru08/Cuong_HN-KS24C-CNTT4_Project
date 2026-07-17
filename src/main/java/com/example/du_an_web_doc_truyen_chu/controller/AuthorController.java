package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.entity.*;
import com.example.du_an_web_doc_truyen_chu.repository.*;
import com.example.du_an_web_doc_truyen_chu.security.CustomUserDetails;
import com.example.du_an_web_doc_truyen_chu.service.FileStorageService;
import com.example.du_an_web_doc_truyen_chu.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.text.Normalizer;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/author")
@RequiredArgsConstructor
public class AuthorController {

    private final NovelRepository novelRepository;
    private final CommentRepository commentRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final GenreRepository genreRepository;
    private final ChapterRepository chapterRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    // ==================== DASHBOARD ====================

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public String dashboard(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        User author = resolveAuthor(userDetails);
        if (author == null) return "redirect:/login";
        List<Novel> novels = getAuthorNovels(author.getId());

        long totalViews = novels.stream().mapToLong(n -> n.getViewCount() == null ? 0L : n.getViewCount()).sum();
        long totalReviews = commentRepository.findAll().stream()
                .filter(c -> c.getNovel() != null && c.getNovel().getAuthor() != null && c.getNovel().getAuthor().getId().equals(author.getId()))
                .count();

        model.addAttribute("totalViews", totalViews);
        model.addAttribute("subscribers", Math.max(0, totalViews / 10));
        model.addAttribute("totalReviews", totalReviews);
        model.addAttribute("points", totalViews / 5 + totalReviews * 10);
        model.addAttribute("viewsTrend", "+0.0%");
        model.addAttribute("subsTrend", "+0.0%");
        model.addAttribute("reviewsTrend", "+0.0%");
        model.addAttribute("pointsTrend", "+0.0%");

        List<Map<String, Object>> activities = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(author.getId()))
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(20)
                .map(this::toActivity)
                .toList();
        model.addAttribute("activities", activities);
        model.addAttribute("chartData", buildChartData(novels));
        return "author/dashboard";
    }

    // ==================== MY NOVELS ====================

    @GetMapping("/novels")
    @Transactional(readOnly = true)
    public String myNovels(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        User author = resolveAuthor(userDetails);
        if (author == null) return "redirect:/login";
        List<Novel> authorNovels = getAuthorNovels(author.getId());
        List<Map<String, Object>> novels = authorNovels.stream()
                .map(this::toNovelCard)
                .toList();
        model.addAttribute("novels", novels);
        model.addAttribute("novelCount", novels.size());
        model.addAttribute("totalChapters", novels.stream().mapToInt(n -> (int) n.get("chapters")).sum());
        model.addAttribute("totalViews", novels.stream().mapToLong(n -> (long) n.get("views")).sum());
        model.addAttribute("avgRating", calculateAvgRating(authorNovels));
        return "author/novels";
    }

    // ==================== CREATE NOVEL ====================

    @GetMapping("/create-novel")
    public String createNovel(Model model) {
        model.addAttribute("genres", genreRepository.findAll());
        return "author/create";
    }

    @Transactional
    @PostMapping("/create-novel")
    public String submitNovel(
            @RequestParam("title") String title,
            @RequestParam("description") String description,
            @RequestParam(value = "genres", required = false) String genresStr,
            @RequestParam(value = "coverImage", required = false) MultipartFile coverImage,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Model model) {

        User author = resolveAuthor(userDetails);
        if (author == null) return "redirect:/login";

        String slug = generateSlug(title);
        String coverUrl = null;
        if (coverImage != null && !coverImage.isEmpty()) {
            try {
                coverUrl = fileStorageService.storeCover(coverImage);
            } catch (Exception e) {
                model.addAttribute("error", "Failed to upload cover image: " + e.getMessage());
                model.addAttribute("genres", genreRepository.findAll());
                return "author/create";
            }
        }

        Novel novel = Novel.builder()
                .title(title)
                .slug(slug)
                .coverUrl(coverUrl)
                .summary(description)
                .status(Novel.NovelStatus.PENDING_APPROVAL)
                .author(author)
                .viewCount(0L)
                .build();

        if (genresStr != null && !genresStr.isBlank()) {
            List<Genre> allGenres = genreRepository.findAll();
            for (String name : genresStr.split(",")) {
                String trimmed = name.trim();
                if (!trimmed.isEmpty()) {
                    allGenres.stream()
                            .filter(g -> g.getName().equalsIgnoreCase(trimmed))
                            .findFirst()
                            .ifPresent(novel.getGenres()::add);
                }
            }
        }

        novelRepository.save(novel);
        return "redirect:/author/novels";
    }

    // ==================== CHAPTER LIST ====================

    @GetMapping("/novels/{novelId}/chapters")
    @Transactional(readOnly = true)
    public String chapterList(@PathVariable Long novelId,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              Model model) {
        User author = resolveAuthor(userDetails);
        if (author == null) return "redirect:/login";

        Novel novel = novelRepository.findById(novelId).orElse(null);
        if (novel == null || novel.getAuthor() == null || !novel.getAuthor().getId().equals(author.getId())) {
            return "redirect:/author/novels";
        }

        List<Chapter> chapters = chapterRepository.findByNovelIdOrderByChapterNumberAsc(novelId);

        model.addAttribute("novelId", novelId);
        model.addAttribute("novelTitle", novel.getTitle());
        model.addAttribute("chapters", chapters.stream().map(ch -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", ch.getId());
            map.put("number", ch.getChapterNumber());
            map.put("title", ch.getTitle());
            map.put("status", ch.getStatus().name());
            map.put("statusLabel", switch (ch.getStatus()) {
                case DRAFT -> "Draft";
                case PUBLISHED -> "Published";
                case SCHEDULED -> "Scheduled";
            });
            map.put("wordCount", ch.getContent() != null ? ch.getContent().replaceAll("<[^>]*>", "").split("\\s+").length : 0);
            map.put("createdAt", ch.getCreatedAt() != null ? ch.getCreatedAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")) : "");
            map.put("updatedAt", ch.getUpdatedAt() != null ? ch.getUpdatedAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")) : "");
            return map;
        }).toList());

        long draftCount = chapters.stream().filter(ch -> ch.getStatus() == Chapter.ChapterStatus.DRAFT).count();
        long publishedCount = chapters.stream().filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED).count();
        model.addAttribute("totalChapters", chapters.size());
        model.addAttribute("draftCount", draftCount);
        model.addAttribute("publishedCount", publishedCount);

        return "author/chapters";
    }

    // ==================== CHAPTER EDITOR ====================

    @GetMapping("/chapter-editor")
    @Transactional(readOnly = true)
    public String chapterEditor(@RequestParam Long novelId,
                                @RequestParam(required = false) Long chapterId,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                Model model) {
        User author = resolveAuthor(userDetails);
        if (author == null) return "redirect:/login";

        Novel novel = novelRepository.findById(novelId).orElse(null);
        if (novel == null || novel.getAuthor() == null || !novel.getAuthor().getId().equals(author.getId())) {
            return "redirect:/author/novels";
        }

        model.addAttribute("novelId", novelId);
        model.addAttribute("novelTitle", novel.getTitle());

        if (chapterId != null) {
            Chapter chapter = chapterRepository.findById(chapterId).orElse(null);
            if (chapter != null && chapter.getNovel().getId().equals(novelId)) {
                model.addAttribute("chapterId", chapter.getId());
                model.addAttribute("chapterNumber", chapter.getChapterNumber());
                model.addAttribute("chapterTitle", chapter.getTitle());
                model.addAttribute("chapterContent", chapter.getContent());
                model.addAttribute("chapterStatus", chapter.getStatus().name());
                model.addAttribute("isEdit", true);
                return "author/chapter-editor";
            }
        }

        int nextNum = novel.getChapters().stream()
                .mapToInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber())
                .max().orElse(0) + 1;
        model.addAttribute("chapterNumber", nextNum);
        model.addAttribute("chapterTitle", "");
        model.addAttribute("chapterContent", "");
        model.addAttribute("chapterStatus", "");
        model.addAttribute("isEdit", false);
        return "author/chapter-editor";
    }

    @PostMapping("/chapter-editor/save")
    @Transactional
    public String saveChapter(
            @RequestParam Long novelId,
            @RequestParam(required = false) Long chapterId,
            @RequestParam Integer chapterNumber,
            @RequestParam(required = false, defaultValue = "") String chapterTitle,
            @RequestParam String chapterContent,
            @RequestParam String action,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        User author = resolveAuthor(userDetails);
        if (author == null) return "redirect:/login";

        Novel novel = novelRepository.findById(novelId).orElse(null);
        if (novel == null || novel.getAuthor() == null || !novel.getAuthor().getId().equals(author.getId())) {
            return "redirect:/author/novels";
        }

        Chapter chapter;
        if (chapterId != null) {
            chapter = chapterRepository.findById(chapterId).orElse(null);
            if (chapter == null || chapter.getNovel() == null || !chapter.getNovel().getId().equals(novelId)) {
                return "redirect:/author/novels";
            }
        } else {
            chapter = Chapter.builder()
                    .novel(novel)
                    .build();
        }

        chapter.setChapterNumber(chapterNumber);
        chapter.setTitle(chapterTitle.isEmpty() ? "Chapter " + chapterNumber : chapterTitle);
        chapter.setContent(chapterContent);

        if ("publish".equals(action)) {
            chapter.setStatus(Chapter.ChapterStatus.PUBLISHED);
        } else {
            chapter.setStatus(Chapter.ChapterStatus.DRAFT);
        }

        chapterRepository.save(chapter);
        if ("publish".equals(action)) {
            notificationService.notifyChapterPublished(author, novel, chapter);
            notificationService.notifyBookmarkers(author, novel, chapter);
        }
        return "redirect:/author/novels/" + novelId + "/chapters";
    }

    @PostMapping("/chapters/{chapterId}/delete")
    @Transactional
    public String deleteChapter(@PathVariable Long chapterId,
                                @AuthenticationPrincipal CustomUserDetails userDetails) {
        User author = resolveAuthor(userDetails);
        if (author == null) return "redirect:/login";

        Chapter chapter = chapterRepository.findById(chapterId).orElse(null);
        if (chapter == null || chapter.getNovel() == null) return "redirect:/author/novels";

        if (chapter.getNovel().getAuthor() == null || !chapter.getNovel().getAuthor().getId().equals(author.getId())) {
            return "redirect:/author/novels";
        }

        Long novelId = chapter.getNovel().getId();
        chapterRepository.deleteById(chapterId);
        return "redirect:/author/novels/" + novelId + "/chapters";
    }

    // ==================== EDIT NOVEL ====================

    @GetMapping("/novels/{novelId}/edit")
    @Transactional(readOnly = true)
    public String editNovel(@PathVariable Long novelId,
                            @AuthenticationPrincipal CustomUserDetails userDetails,
                            Model model) {
        User author = resolveAuthor(userDetails);
        if (author == null) return "redirect:/login";

        Novel novel = novelRepository.findById(novelId).orElse(null);
        if (novel == null || novel.getAuthor() == null || !novel.getAuthor().getId().equals(author.getId())) {
            return "redirect:/author/novels";
        }

        model.addAttribute("novelId", novel.getId());
        model.addAttribute("novelTitle", novel.getTitle());
        model.addAttribute("novelSummary", novel.getSummary());
        model.addAttribute("novelCoverUrl", novel.getCoverUrl());
        model.addAttribute("novelGenres", novel.getGenres().stream().map(Genre::getName).toList());
        model.addAttribute("novelStatus", novel.getStatus().name());
        model.addAttribute("genres", genreRepository.findAll());
        return "author/edit-novel";
    }

    @PostMapping("/novels/{novelId}/edit")
    @Transactional
    public String updateNovel(@PathVariable Long novelId,
                              @RequestParam String title,
                              @RequestParam String description,
                              @RequestParam(value = "genres", required = false) String genresStr,
                              @RequestParam(value = "coverImage", required = false) MultipartFile coverImage,
                              @AuthenticationPrincipal CustomUserDetails userDetails) {
        User author = resolveAuthor(userDetails);
        if (author == null) return "redirect:/login";

        Novel novel = novelRepository.findById(novelId).orElse(null);
        if (novel == null || novel.getAuthor() == null || !novel.getAuthor().getId().equals(author.getId())) {
            return "redirect:/author/novels";
        }

        novel.setTitle(title);
        novel.setSummary(description);

        if (coverImage != null && !coverImage.isEmpty()) {
            try {
                String coverUrl = fileStorageService.storeCover(coverImage);
                novel.setCoverUrl(coverUrl);
            } catch (Exception e) {
                throw new RuntimeException("Failed to upload cover image: " + e.getMessage(), e);
            }
        }

        novel.getGenres().clear();
        if (genresStr != null && !genresStr.isBlank()) {
            List<Genre> allGenres = genreRepository.findAll();
            for (String name : genresStr.split(",")) {
                String trimmed = name.trim();
                if (!trimmed.isEmpty()) {
                    allGenres.stream()
                            .filter(g -> g.getName().equalsIgnoreCase(trimmed))
                            .findFirst()
                            .ifPresent(novel.getGenres()::add);
                }
            }
        }

        novelRepository.save(novel);
        return "redirect:/author/novels";
    }

    // ==================== HELPERS ====================

    private List<Novel> getAuthorNovels(Long authorId) {
        return novelRepository.findAll().stream()
                .filter(n -> n.getAuthor() != null && n.getAuthor().getId().equals(authorId))
                .toList();
    }

    private double calculateAvgRating(List<Novel> novels) {
        return commentRepository.findAll().stream()
                .filter(c -> c.getNovel() != null && novels.stream().anyMatch(n -> n.getId().equals(c.getNovel().getId())))
                .map(Comment::getRatingStars)
                .filter(r -> r != null)
                .mapToInt(Integer::intValue)
                .average().orElse(4.5);
    }

    private User resolveAuthor(CustomUserDetails userDetails) {
        if (userDetails != null) {
            return userRepository.findById(userDetails.getId()).orElse(null);
        }
        return null;
    }

    private Map<String, Object> toActivity(Notification n) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("avatar", "https://placehold.co/40x40/6366f1/ffffff?text=SY");
        map.put("user", "System");
        map.put("action", "updated");
        map.put("target", n.getTitle() != null ? n.getTitle() : "Unknown");
        map.put("detail", n.getMessage() == null ? "" : n.getMessage());
        map.put("time", relativeTime(n.getCreatedAt()));
        map.put("type", "approval");
        return map;
    }

    private List<Integer> buildChartData(List<Novel> novels) {
        long base = Math.max(10L, novels.stream().mapToLong(n -> n.getViewCount() == null ? 0L : n.getViewCount()).sum() / 30);
        return java.util.stream.IntStream.range(0, 30)
                .map(i -> (int) Math.min(160, Math.max(10, (base / 1000) + (i * 3 % 50))))
                .boxed().toList();
    }

    private Map<String, Object> toNovelCard(Novel novel) {
        int chapters = novel.getChapters().size();
        String status = switch (novel.getStatus()) {
            case ONGOING -> "Ongoing";
            case COMPLETED -> "Completed";
            case PENDING_APPROVAL -> "Pending Approval";
            case REJECTED -> "Rejected";
            case DRAFT -> "Draft";
        };
        String category = novel.getGenres().isEmpty() ? "Uncategorized" : novel.getGenres().get(0).getName();
        double rating = commentRepository.findByNovelIdAndStatusOrderByCreatedAtDesc(
                        novel.getId(), Comment.CommentStatus.APPROVED).stream()
                .map(Comment::getRatingStars)
                .filter(r -> r != null)
                .mapToInt(Integer::intValue)
                .average().orElse(4.5);
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("id", novel.getId());
        map.put("coverUrl", novel.getCoverUrl() != null ? novel.getCoverUrl() : "");
        map.put("title", novel.getTitle());
        map.put("status", status);
        map.put("chapters", chapters);
        map.put("views", novel.getViewCount() == null ? 0L : novel.getViewCount());
        map.put("rating", Math.round(rating * 10.0) / 10.0);
        map.put("lastUpdated", relativeTime(novel.getUpdatedAt()));
        map.put("category", category);
        map.put("pendingChapters", 0);
        return map;
    }

    private String relativeTime(java.time.LocalDateTime dt) {
        if (dt == null) return "unknown";
        var d = java.time.Duration.between(dt, java.time.LocalDateTime.now());
        if (d.toDays() > 0) return d.toDays() + " days ago";
        if (d.toHours() > 0) return d.toHours() + " hours ago";
        if (d.toMinutes() > 0) return d.toMinutes() + " minutes ago";
        return "just now";
    }

    private String generateSlug(String title) {
        String normalized = Normalizer.normalize(title.toLowerCase(), Normalizer.Form.NFD);
        Pattern pattern = Pattern.compile("[^a-z0-9]+");
        String slug = pattern.matcher(normalized).replaceAll("-").replaceAll("^-|-$", "");
        return slug + "-" + System.currentTimeMillis();
    }
}
