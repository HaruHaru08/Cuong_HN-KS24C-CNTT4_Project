package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.entity.Bookmark;
import com.example.du_an_web_doc_truyen_chu.entity.ReadingHistory;
import com.example.du_an_web_doc_truyen_chu.repository.BookmarkRepository;
import com.example.du_an_web_doc_truyen_chu.repository.ReadingHistoryRepository;
import com.example.du_an_web_doc_truyen_chu.security.CustomUserDetails;
import com.example.du_an_web_doc_truyen_chu.service.BookmarkService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/library")
@RequiredArgsConstructor
public class LibraryController {

    private final BookmarkRepository bookmarkRepository;
    private final ReadingHistoryRepository readingHistoryRepository;
    private final BookmarkService bookmarkService;

    @GetMapping
    @Transactional(readOnly = true)
    public String library(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        if (userDetails == null) {
            return "redirect:/login";
        }

        List<ReadingHistory> histories = readingHistoryRepository.findByUserIdOrderByUpdatedAtDesc(userDetails.getId());
        Map<Long, ReadingHistory> latestHistoryByNovel = histories.stream()
                .collect(java.util.stream.Collectors.toMap(
                        h -> h.getNovel().getId(),
                        h -> h,
                        (a, b) -> a.getUpdatedAt().isAfter(b.getUpdatedAt()) ? a : b
                ));

        List<Map<String, Object>> bookmarks = bookmarkRepository.findByUserIdOrderByCreatedAtDesc(userDetails.getId()).stream()
                .map(bookmark -> toBookmarkModel(bookmark, latestHistoryByNovel.get(bookmark.getNovel().getId())))
                .toList();
        model.addAttribute("bookmarks", bookmarks);
        model.addAttribute("bookmarkCount", bookmarks.size());

        List<Map<String, Object>> history = histories.stream()
                .limit(30)
                .map(this::toHistoryModel)
                .toList();
        model.addAttribute("history", history);

        return "library";
    }

    @PostMapping("/bookmark/remove")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> removeBookmark(
            @RequestParam Long novelId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Please login first"));
        }
        bookmarkRepository.deleteByUserIdAndNovelId(userDetails.getId(), novelId);
        return ResponseEntity.ok(Map.of("success", true, "message", "Bookmark removed"));
    }

    private Map<String, Object> toBookmarkModel(Bookmark bookmark, ReadingHistory latestHistory) {
        var novel = bookmark.getNovel();
        int totalChapters = novel.getChapters() == null ? 0 : novel.getChapters().size();
        int readChapters = latestHistory != null && latestHistory.getChapter() != null && latestHistory.getChapter().getChapterNumber() != null
                ? latestHistory.getChapter().getChapterNumber()
                : 0;
        String category = novel.getGenres().isEmpty() ? "Uncategorized" : novel.getGenres().get(0).getName();

        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("id", novel.getId());
        map.put("coverUrl", novel.getCoverUrl() != null ? novel.getCoverUrl() : "");
        map.put("title", novel.getTitle());
        map.put("author", novel.getAuthor() != null ? novel.getAuthor().getUsername() : "Unknown");
        map.put("totalChapters", totalChapters);
        map.put("readChapters", readChapters);
        map.put("category", category);
        return map;
    }

    private Map<String, Object> toHistoryModel(ReadingHistory history) {
        String dateLabel = groupDateLabel(history.getUpdatedAt());
        int progress = history.getProgressPercentage() == null ? 0 : (int) Math.round(history.getProgressPercentage());
        String chapterText = history.getChapter() == null
                ? "Chapter N/A"
                : "Chapter " + history.getChapter().getChapterNumber() + " - " + history.getChapter().getTitle();

        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("id", history.getId());
        map.put("novelId", history.getNovel().getId());
        map.put("chapterId", history.getChapter() != null ? history.getChapter().getId() : 0L);
        map.put("coverUrl", history.getNovel().getCoverUrl() != null ? history.getNovel().getCoverUrl() : "");
        map.put("title", history.getNovel().getTitle());
        map.put("chapter", chapterText);
        map.put("date", dateLabel);
        map.put("progress", progress);
        return map;
    }

    private String groupDateLabel(java.time.LocalDateTime updatedAt) {
        java.time.LocalDate d = updatedAt.toLocalDate();
        java.time.LocalDate now = java.time.LocalDate.now();
        if (d.equals(now)) return "Today";
        if (d.equals(now.minusDays(1))) return "Yesterday";
        return "Last Week";
    }
}
