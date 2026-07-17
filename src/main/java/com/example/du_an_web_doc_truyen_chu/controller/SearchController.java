package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.entity.Comment;
import com.example.du_an_web_doc_truyen_chu.entity.Genre;
import com.example.du_an_web_doc_truyen_chu.entity.Novel;
import com.example.du_an_web_doc_truyen_chu.entity.NovelDTO;
import com.example.du_an_web_doc_truyen_chu.repository.CommentRepository;
import com.example.du_an_web_doc_truyen_chu.repository.GenreRepository;
import com.example.du_an_web_doc_truyen_chu.repository.NovelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Controller
@RequestMapping("/search")
@RequiredArgsConstructor
public class SearchController {

    private static final int PAGE_SIZE = 12;

    private final NovelRepository novelRepository;
    private final GenreRepository genreRepository;
    private final CommentRepository commentRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public String search(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestParam(required = false) List<String> categories,
            @RequestParam(required = false, defaultValue = "all") String status,
            @RequestParam(required = false, defaultValue = "0") int minChapters,
            @RequestParam(required = false, defaultValue = "5000") int maxChapters,
            @RequestParam(required = false, defaultValue = "0") long minViews,
            @RequestParam(required = false, defaultValue = "10000000") long maxViews,
            @RequestParam(required = false, defaultValue = "latest") String sort,
            @RequestParam(required = false, defaultValue = "1") int page,
            Model model
    ) {
        int safeMinChapters = Math.min(minChapters, maxChapters);
        int safeMaxChapters = Math.max(minChapters, maxChapters);
        long safeMinViews = Math.min(minViews, maxViews);
        long safeMaxViews = Math.max(minViews, maxViews);

        List<NovelSearchItem> filtered = filterNovels(
                novelRepository.findAll(),
                q,
                categories,
                status,
                safeMinChapters,
                safeMaxChapters,
                safeMinViews,
                safeMaxViews,
                sort
        );

        int totalItems = filtered.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / PAGE_SIZE));
        int currentPage = Math.max(1, Math.min(page, totalPages));

        int fromIndex = (currentPage - 1) * PAGE_SIZE;
        int toIndex = Math.min(fromIndex + PAGE_SIZE, totalItems);
        List<NovelDTO> pageItems = fromIndex >= totalItems
                ? List.of()
                : filtered.subList(fromIndex, toIndex).stream()
                .map(this::toNovelDto)
                .toList();

        model.addAttribute("novels", pageItems);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("totalItems", totalItems);
        model.addAttribute("q", q);
        model.addAttribute("selectedCategories", categories == null ? List.of() : categories);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("minChapters", safeMinChapters);
        model.addAttribute("maxChapters", safeMaxChapters);
        model.addAttribute("minViews", safeMinViews);
        model.addAttribute("maxViews", safeMaxViews);
        model.addAttribute("sort", sort);
        model.addAttribute("allCategories", getAllFilterCategories());
        model.addAttribute("pageRange", buildPageRange(currentPage, totalPages));

        return "search";
    }

    private List<Integer> buildPageRange(int current, int total) {
        int start = Math.max(1, current - 2);
        int end = Math.min(total, current + 2);
        if (end - start < 4) {
            if (start == 1) end = Math.min(total, start + 4);
            else start = Math.max(1, end - 4);
        }
        return IntStream.rangeClosed(start, end).boxed().collect(Collectors.toList());
    }

    private List<NovelSearchItem> filterNovels(List<Novel> novels, String q, List<String> categories, String status,
                                               int minChapters, int maxChapters, long minViews, long maxViews, String sort) {
        String qLower = q == null ? "" : q.trim().toLowerCase();
        List<String> normalizedCategories = categories == null ? List.of() : categories;

        return novels.stream()
                .filter(this::isBrowseableStatus)
                .map(novel -> new NovelSearchItem(novel, resolveLatestPublishedChapterNumber(novel), calculateNovelRating(novel)))
                .filter(item -> qLower.isEmpty()
                        || item.novel().getTitle().toLowerCase().contains(qLower)
                        || item.authorName().toLowerCase().contains(qLower))
                .filter(item -> normalizedCategories.isEmpty() || item.genreNames().stream().anyMatch(normalizedCategories::contains))
                .filter(item -> status.equals("all") || item.displayStatus().equalsIgnoreCase(status))
                .filter(item -> item.chapterCount() >= minChapters && item.chapterCount() <= maxChapters)
                .filter(item -> item.viewCount() >= minViews && item.viewCount() <= maxViews)
                .sorted(switch (sort) {
                    case "views" -> Comparator.comparingLong(NovelSearchItem::viewCount).reversed();
                    case "rating" -> Comparator.comparingDouble(NovelSearchItem::rating).reversed();
                    case "title" -> Comparator.comparing(item -> item.novel().getTitle(), String.CASE_INSENSITIVE_ORDER);
                    default -> Comparator.comparing((NovelSearchItem item) -> item.novel().getUpdatedAt()).reversed();
                })
                .toList();
    }

    private int resolveLatestPublishedChapterNumber(Novel novel) {
        return novel.getChapters().stream()
                .filter(ch -> ch.getStatus() == com.example.du_an_web_doc_truyen_chu.entity.Chapter.ChapterStatus.PUBLISHED)
                .mapToInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber())
                .max()
                .orElse(0);
    }

    private List<String> getAllFilterCategories() {
        return genreRepository.findAll().stream()
                .map(Genre::getName)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    private boolean isBrowseableStatus(Novel novel) {
        return novel.getStatus() == Novel.NovelStatus.ONGOING || novel.getStatus() == Novel.NovelStatus.COMPLETED;
    }

    private double calculateNovelRating(Novel novel) {
        return commentRepository.findByNovelIdAndStatusOrderByCreatedAtDesc(
                        novel.getId(), Comment.CommentStatus.APPROVED).stream()
                .map(Comment::getRatingStars)
                .filter(r -> r != null)
                .mapToInt(Integer::intValue)
                .average().orElse(4.5);
    }

    private NovelDTO toNovelDto(NovelSearchItem item) {
        Novel novel = item.novel();
        String primaryCategory = item.genreNames().isEmpty() ? "Uncategorized" : item.genreNames().get(0);

        return NovelDTO.builder()
                .id(novel.getId())
                .title(novel.getTitle())
                .author(item.authorName())
                .coverUrl(novel.getCoverUrl())
                .description(novel.getSummary())
                .tags(item.genreNames())
                .status(item.displayStatus())
                .latestChapter("Chapter " + item.chapterCount())
                .viewCount(item.viewCount())
                .rating(item.rating())
                .category(primaryCategory)
                .build();
    }

    private record NovelSearchItem(Novel novel, int chapterCount, double rating) {
        private String authorName() {
            return novel.getAuthor() != null ? novel.getAuthor().getUsername() : "Unknown";
        }

        private long viewCount() {
            return novel.getViewCount() == null ? 0L : novel.getViewCount();
        }

        private List<String> genreNames() {
            return novel.getGenres().stream().map(Genre::getName).toList();
        }

        private String displayStatus() {
            return switch (novel.getStatus()) {
                case ONGOING -> "Ongoing";
                case COMPLETED -> "Completed";
                default -> "Unknown";
            };
        }
    }
}
