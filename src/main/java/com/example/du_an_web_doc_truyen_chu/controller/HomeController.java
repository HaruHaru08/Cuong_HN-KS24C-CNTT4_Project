package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.entity.Comment;
import com.example.du_an_web_doc_truyen_chu.entity.Genre;
import com.example.du_an_web_doc_truyen_chu.entity.Novel;
import com.example.du_an_web_doc_truyen_chu.repository.CommentRepository;
import com.example.du_an_web_doc_truyen_chu.repository.GenreRepository;
import com.example.du_an_web_doc_truyen_chu.repository.NovelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private final NovelRepository novelRepository;
    private final GenreRepository genreRepository;
    private final CommentRepository commentRepository;

    public record NovelDto(
            Long id, String title, String coverUrl, List<String> tags,
            String status, String author, String description,
            double rating, String latestChapter, String category, Long viewCount
    ) {}

    public record RankDto(
            int rank, Long id, String title, String author, double rating, Long views
    ) {}

    private double calculateNovelRating(Novel novel) {
        return commentRepository.findByNovelIdAndStatusOrderByCreatedAtDesc(
                        novel.getId(), Comment.CommentStatus.APPROVED).stream()
                .map(Comment::getRatingStars)
                .filter(r -> r != null)
                .mapToInt(Integer::intValue)
                .average().orElse(4.5);
    }

    private NovelDto mapToNovelDto(Novel novel) {
        return new NovelDto(
                novel.getId(),
                novel.getTitle(),
                novel.getCoverUrl(),
                novel.getGenres().stream().map(Genre::getName).toList(),
                novel.getStatus() != null ? novel.getStatus().name() : "ONGOING",
                novel.getAuthor() != null ? novel.getAuthor().getUsername() : "Unknown",
                novel.getSummary(),
                Math.round(calculateNovelRating(novel) * 10.0) / 10.0,
                "Ongoing",
                novel.getGenres().isEmpty() ? "Novel" : novel.getGenres().get(0).getName(),
                novel.getViewCount() == null ? 0L : novel.getViewCount()
        );
    }

    @GetMapping({"/", "/home"})
    @Transactional(readOnly = true)
    public String home(Model model) {
        List<Novel> allNovels = novelRepository.findAll().stream()
                .filter(n -> n.getStatus() == Novel.NovelStatus.ONGOING || n.getStatus() == Novel.NovelStatus.COMPLETED)
                .toList();

        List<NovelDto> featuredNovels = allNovels.stream()
                .sorted(Comparator.comparingLong((Novel n) -> n.getViewCount() == null ? 0L : n.getViewCount()).reversed())
                .limit(4)
                .map(this::mapToNovelDto)
                .toList();
        model.addAttribute("featuredNovels", featuredNovels);

        List<NovelDto> newUpdates = allNovels.stream()
                .sorted(Comparator.comparing(Novel::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .limit(8)
                .map(this::mapToNovelDto)
                .toList();
        model.addAttribute("newUpdates", newUpdates);

        List<NovelDto> mostView = allNovels.stream()
                .sorted(Comparator.comparingLong((Novel n) -> n.getViewCount() == null ? 0L : n.getViewCount()).reversed())
                .limit(8)
                .map(this::mapToNovelDto)
                .toList();
        model.addAttribute("mostView", mostView);

        List<Novel> topNovels = allNovels.stream()
                .sorted(Comparator.comparingLong((Novel n) -> n.getViewCount() == null ? 0L : n.getViewCount()).reversed())
                .limit(10)
                .toList();

        List<RankDto> rankData = IntStream.range(0, topNovels.size())
                .mapToObj(i -> {
                    Novel novel = topNovels.get(i);
                    return new RankDto(
                            i + 1,
                            novel.getId(),
                            novel.getTitle(),
                            novel.getAuthor() != null ? novel.getAuthor().getUsername() : "Unknown",
                            Math.round(calculateNovelRating(novel) * 10.0) / 10.0,
                            novel.getViewCount() == null ? 0L : novel.getViewCount()
                    );
                })
                .toList();

        model.addAttribute("dailyRank", rankData);
        model.addAttribute("weeklyRank", rankData);
        model.addAttribute("monthlyRank", rankData);

        List<Genre> categories = genreRepository.findAll();
        model.addAttribute("categories", categories);

        return "index";
    }
}
