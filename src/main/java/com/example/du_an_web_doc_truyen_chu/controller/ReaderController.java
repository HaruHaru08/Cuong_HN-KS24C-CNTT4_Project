package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.entity.Chapter;
import com.example.du_an_web_doc_truyen_chu.entity.Novel;
import com.example.du_an_web_doc_truyen_chu.entity.ReadingHistory;
import com.example.du_an_web_doc_truyen_chu.repository.ChapterRepository;
import com.example.du_an_web_doc_truyen_chu.repository.NovelRepository;
import com.example.du_an_web_doc_truyen_chu.repository.ReadingHistoryRepository;
import com.example.du_an_web_doc_truyen_chu.repository.UserRepository;
import com.example.du_an_web_doc_truyen_chu.security.CustomUserDetails;
import com.example.du_an_web_doc_truyen_chu.service.ViewStatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/reader")
@RequiredArgsConstructor
public class ReaderController {

    private final ChapterRepository chapterRepository;
    private final NovelRepository novelRepository;
    private final ReadingHistoryRepository readingHistoryRepository;
    private final UserRepository userRepository;
    private final ViewStatService viewStatService;

    @GetMapping
    @Transactional
    public String read(
            @RequestParam(required = false) Long chapterId,
            @RequestParam(required = false) Long novelId,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Model model
    ) {
        Chapter currentChapter = resolveChapter(chapterId, novelId);
        if (currentChapter == null) {
            return "redirect:/search";
        }

        Novel novel = currentChapter.getNovel();
        novelRepository.incrementViewCount(novel.getId());
        viewStatService.recordView(novel);

        List<Chapter> published = novel.getChapters().stream()
                .filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                .sorted(java.util.Comparator.comparingInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()))
                .toList();
        int currentIndex = findCurrentIndex(published, currentChapter.getId());
        Chapter previousChapter = currentIndex > 0 ? published.get(currentIndex - 1) : null;
        Chapter nextChapter = currentIndex >= 0 && currentIndex < published.size() - 1 ? published.get(currentIndex + 1) : null;

        ReadingHistory readingHistory = null;
        if (userDetails != null) {
            readingHistory = readingHistoryRepository.findByUserIdAndNovelId(userDetails.getId(), novel.getId()).orElse(null);
        }

        model.addAttribute("novelTitle", novel.getTitle());
        model.addAttribute("novelId", novel.getId());
        model.addAttribute("novelDetailUrl", "/novel/" + novel.getId());
        model.addAttribute("currentChapterId", currentChapter.getId());
        model.addAttribute("chapterNumber", currentChapter.getChapterNumber());
        model.addAttribute("chapterTitle", currentChapter.getTitle());
        model.addAttribute("chapterCount", published.size());
        model.addAttribute("currentChapterIndex", currentIndex + 1);
        model.addAttribute("previousChapterId", previousChapter != null ? previousChapter.getId() : null);
        model.addAttribute("nextChapterId", nextChapter != null ? nextChapter.getId() : null);
        model.addAttribute("hasPreviousChapter", previousChapter != null);
        model.addAttribute("hasNextChapter", nextChapter != null);
        model.addAttribute("savedProgress", readingHistory != null && readingHistory.getProgressPercentage() != null
                ? Math.max(0, Math.min(100, (int) Math.round(readingHistory.getProgressPercentage())))
                : 0);
        model.addAttribute("chapters", published.stream()
                .map(ch -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", ch.getId());
                    item.put("number", ch.getChapterNumber());
                    item.put("title", ch.getTitle());
                    item.put("active", ch.getId().equals(currentChapter.getId()));
                    return item;
                })
                .toList());
        model.addAttribute("content", formatContent(currentChapter.getContent()));

        return "reader";
    }

    @PostMapping("/progress")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> saveProgress(
            @RequestParam Long chapterId,
            @RequestParam int progress,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("saved", false, "message", "Unauthorized"));
        }

        Optional<Chapter> chapterOpt = chapterRepository.findById(chapterId);
        if (chapterOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("saved", false, "message", "Chapter not found"));
        }

        Chapter chapter = chapterOpt.get();
        int normalizedProgress = Math.max(0, Math.min(100, progress));

        ReadingHistory history = readingHistoryRepository.findByUserIdAndNovelId(userDetails.getId(), chapter.getNovel().getId())
                .orElseGet(() -> {
                    ReadingHistory item = new ReadingHistory();
                    item.setUser(userRepository.findById(userDetails.getId()).orElseThrow());
                    item.setNovel(chapter.getNovel());
                    return item;
                });
        history.setChapter(chapter);
        history.setProgressPercentage((double) normalizedProgress);
        readingHistoryRepository.save(history);

        return ResponseEntity.ok(Map.of("saved", true, "progress", normalizedProgress));
    }

    private Chapter resolveChapter(Long chapterId, Long novelId) {
        if (chapterId != null) {
            return chapterRepository.findById(chapterId).orElse(null);
        }
        if (novelId != null) {
            return novelRepository.findById(novelId)
                    .flatMap(n -> n.getChapters().stream()
                            .filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                            .max(java.util.Comparator.comparingInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber())))
                    .orElse(null);
        }
        return novelRepository.findAll().stream()
                .flatMap(n -> n.getChapters().stream())
                .filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                .max(java.util.Comparator.comparingInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()))
                .orElse(null);
    }

    private int findCurrentIndex(List<Chapter> chapters, Long currentChapterId) {
        for (int i = 0; i < chapters.size(); i++) {
            if (chapters.get(i).getId().equals(currentChapterId)) {
                return i;
            }
        }
        return -1;
    }

    private String formatContent(String content) {
        if (content == null || content.isEmpty()) return "";
        String escaped = content
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
        return escaped.replace("\n", "<br>");
    }
}
