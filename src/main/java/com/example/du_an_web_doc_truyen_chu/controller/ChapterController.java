package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.entity.Chapter;
import com.example.du_an_web_doc_truyen_chu.entity.Novel;
import com.example.du_an_web_doc_truyen_chu.repository.NovelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/novel")
@RequiredArgsConstructor
public class ChapterController {

    private static final int PAGE_SIZE = 50;
    private final NovelRepository novelRepository;

    @GetMapping("/chapters")
    @Transactional(readOnly = true)
    public String chapterList(@RequestParam(required = false) Long novelId,
                              @RequestParam(defaultValue = "1") int page,
                              Model model) {
        Novel novel = novelId != null
                ? novelRepository.findById(novelId).orElse(null)
                : novelRepository.findAll().stream().findFirst().orElse(null);

        if (novel == null) {
            return "redirect:/search";
        }

        List<Chapter> chapters = novel.getChapters().stream()
                .filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                .sorted(java.util.Comparator.comparingInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()))
                .toList();

        int totalPages = Math.max(1, (int) Math.ceil((double) chapters.size() / PAGE_SIZE));
        int currentPage = Math.max(1, Math.min(page, totalPages));
        int from = (currentPage - 1) * PAGE_SIZE;
        int to = Math.min(from + PAGE_SIZE, chapters.size());
        List<Chapter> paged = chapters.subList(from, to);

        model.addAttribute("novelTitle", novel.getTitle());
        model.addAttribute("novelId", novel.getId());
        model.addAttribute("author", novel.getAuthor() != null ? novel.getAuthor().getUsername() : "Unknown");
        model.addAttribute("totalChapters", chapters.size());
        model.addAttribute("chapters", paged.stream().map(ch -> Map.of(
                "number", ch.getChapterNumber(),
                "title", ch.getTitle(),
                "slug", "chapter-" + ch.getId(),
                "views", 0L,
                "date", ch.getUpdatedAt() != null ? ch.getUpdatedAt().toLocalDate().toString() : ""
        )).toList());
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("currentPage", currentPage);

        return "chapters";
    }
}
