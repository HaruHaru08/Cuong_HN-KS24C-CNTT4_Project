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

import java.text.Normalizer;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/translator")
@RequiredArgsConstructor
public class TranslatorController {

    private final NovelRepository novelRepository;
    private final ChapterRepository chapterRepository;
    private final CommentRepository commentRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final GenreRepository genreRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public String dashboard(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        User translator = resolveTranslator(userDetails);
        if (translator == null) {
            return "redirect:/login";
        }

        List<Novel> translatedNovels = novelRepository.findAll().stream()
                .filter(n -> n.getTranslator() != null && n.getTranslator().getId().equals(translator.getId()))
                .toList();

        long totalViews = translatedNovels.stream().mapToLong(n -> n.getViewCount() == null ? 0L : n.getViewCount()).sum();
        long totalChapters = translatedNovels.stream().mapToLong(n -> n.getChapters().size()).sum();
        long totalReviews = commentRepository.findAll().stream()
                .filter(c -> c.getNovel() != null && c.getNovel().getTranslator() != null
                        && c.getNovel().getTranslator().getId().equals(translator.getId()))
                .count();
        long points = totalViews / 5 + totalReviews * 10;

        model.addAttribute("totalViews", totalViews);
        model.addAttribute("totalChapters", totalChapters);
        model.addAttribute("totalReviews", totalReviews);
        model.addAttribute("points", points);
        model.addAttribute("translatedNovelCount", translatedNovels.size());
        model.addAttribute("viewsTrend", "+0.0%");
        model.addAttribute("chaptersTrend", "+0.0%");
        model.addAttribute("reviewsTrend", "+0.0%");
        model.addAttribute("pointsTrend", "+0.0%");

        List<Map<String, Object>> activities = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(translator.getId()))
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(20)
                .map(this::toActivity)
                .toList();
        model.addAttribute("activities", activities);
        model.addAttribute("chartData", buildChartData(translatedNovels));

        return "translator/dashboard";
    }

    @GetMapping("/novels")
    @Transactional(readOnly = true)
    public String myNovels(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        User translator = resolveTranslator(userDetails);
        if (translator == null) {
            return "redirect:/login";
        }

        List<Novel> translatedNovels = novelRepository.findAll().stream()
                .filter(n -> n.getTranslator() != null && n.getTranslator().getId().equals(translator.getId()))
                .toList();

        List<Map<String, Object>> novels = translatedNovels.stream()
                .map(this::toNovelCard)
                .toList();

        model.addAttribute("novels", novels);
        model.addAttribute("novelCount", novels.size());
        model.addAttribute("totalChapters", novels.stream().mapToInt(n -> (int) n.get("chapters")).sum());
        model.addAttribute("totalViews", novels.stream().mapToLong(n -> (long) n.get("views")).sum());
        model.addAttribute("avgRating", calculateAvgRating(translatedNovels));
        return "translator/novels";
    }

    @GetMapping("/create-novel")
    @Transactional(readOnly = true)
    public String createNovel(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        User translator = resolveTranslator(userDetails);
        if (translator == null) return "redirect:/login";
        model.addAttribute("genres", genreRepository.findAll());
        return "translator/create";
    }

    @PostMapping("/create-novel")
    @Transactional
    public String submitNovel(
            @RequestParam("title") String title,
            @RequestParam("description") String description,
            @RequestParam(value = "genres", required = false) String genresStr,
            @RequestParam(value = "coverImage", required = false) MultipartFile coverImage,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Model model) {

        User translator = resolveTranslator(userDetails);
        if (translator == null) return "redirect:/login";

        String slug = generateSlug(title);
        String coverUrl = null;
        if (coverImage != null && !coverImage.isEmpty()) {
            try {
                coverUrl = fileStorageService.storeCover(coverImage);
            } catch (Exception e) {
                model.addAttribute("error", "Failed to upload cover image: " + e.getMessage());
                model.addAttribute("genres", genreRepository.findAll());
                return "translator/create";
            }
        }

        Novel novel = Novel.builder()
                .title(title)
                .slug(slug)
                .coverUrl(coverUrl)
                .summary(description)
                .status(Novel.NovelStatus.PENDING_APPROVAL)
                .author(translator)
                .translator(translator)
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
        return "redirect:/translator/novels";
    }

    @PostMapping("/save-draft")
    @Transactional
    public String saveDraft(
            @RequestParam("title") String title,
            @RequestParam("description") String description,
            @RequestParam(value = "genres", required = false) String genresStr,
            @RequestParam(value = "coverImage", required = false) MultipartFile coverImage,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Model model) {

        User translator = resolveTranslator(userDetails);
        if (translator == null) return "redirect:/login";

        String slug = generateSlug(title);
        String coverUrl = null;
        if (coverImage != null && !coverImage.isEmpty()) {
            try {
                coverUrl = fileStorageService.storeCover(coverImage);
            } catch (Exception e) {
                model.addAttribute("error", "Failed to upload cover image: " + e.getMessage());
                model.addAttribute("genres", genreRepository.findAll());
                return "translator/create";
            }
        }

        Novel novel = Novel.builder()
                .title(title)
                .slug(slug)
                .coverUrl(coverUrl)
                .summary(description)
                .status(Novel.NovelStatus.DRAFT)
                .author(translator)
                .translator(translator)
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
        return "redirect:/translator/novels";
    }

    @GetMapping("/chapter-editor")
    @Transactional(readOnly = true)
    public String chapterEditor(@RequestParam(required = false) Long novelId,
                                @RequestParam(required = false) Long chapterId,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                Model model) {
        User translator = resolveTranslator(userDetails);
        if (translator == null) return "redirect:/login";

        if (novelId != null) {
            Novel novel = novelRepository.findById(novelId).orElse(null);
            if (novel != null && novel.getTranslator() != null
                    && novel.getTranslator().getId().equals(translator.getId())) {
                model.addAttribute("novelTitle", novel.getTitle());
                model.addAttribute("novelId", novelId);

                if (chapterId != null) {
                    Chapter chapter = chapterRepository.findById(chapterId).orElse(null);
                    if (chapter != null && chapter.getNovel().getId().equals(novelId)) {
                        model.addAttribute("chapterNumber", chapter.getChapterNumber());
                        model.addAttribute("chapterTitle", chapter.getTitle());
                        model.addAttribute("chapterContent", chapter.getContent());
                        model.addAttribute("chapterId", chapterId);
                        model.addAttribute("isEdit", true);
                    }
                } else {
                    int nextNum = novel.getChapters().stream()
                            .mapToInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber())
                            .max().orElse(0) + 1;
                    model.addAttribute("chapterNumber", nextNum);
                    model.addAttribute("chapterTitle", "");
                    model.addAttribute("chapterContent", "");
                    model.addAttribute("isEdit", false);
                }
                return "translator/chapter-editor";
            }
        }

        return "redirect:/translator/novels";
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

        User translator = resolveTranslator(userDetails);
        if (translator == null) return "redirect:/login";

        Novel novel = novelRepository.findById(novelId).orElse(null);
        if (novel == null || novel.getTranslator() == null
                || !novel.getTranslator().getId().equals(translator.getId())) {
            return "redirect:/translator/novels";
        }

        Chapter chapter;
        if (chapterId != null) {
            chapter = chapterRepository.findById(chapterId).orElse(null);
            if (chapter == null || !chapter.getNovel().getId().equals(novelId)) {
                return "redirect:/translator/novels";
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
            notificationService.notifyChapterPublished(translator, novel, chapter);
            notificationService.notifyBookmarkers(translator, novel, chapter);
        }
        return "redirect:/translator/novels/" + novelId + "/chapters";
    }

    @GetMapping("/novels/{novelId}/chapters")
    @Transactional(readOnly = true)
    public String chapterList(@PathVariable Long novelId,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              Model model) {
        User translator = resolveTranslator(userDetails);
        if (translator == null) return "redirect:/login";

        Novel novel = novelRepository.findById(novelId).orElse(null);
        if (novel == null || novel.getTranslator() == null
                || !novel.getTranslator().getId().equals(translator.getId())) {
            return "redirect:/translator/novels";
        }

        List<Chapter> chapters = chapterRepository.findByNovelIdOrderByChapterNumberAsc(novelId);

        model.addAttribute("novelId", novelId);
        model.addAttribute("novelTitle", novel.getTitle());
        model.addAttribute("chapters", chapters);

        return "translator/chapters";
    }

    @GetMapping("/novels/{novelId}/edit")
    @Transactional(readOnly = true)
    public String editNovel(@PathVariable Long novelId,
                            @AuthenticationPrincipal CustomUserDetails userDetails,
                            Model model) {
        User translator = resolveTranslator(userDetails);
        if (translator == null) return "redirect:/login";

        Novel novel = novelRepository.findById(novelId).orElse(null);
        if (novel == null || novel.getTranslator() == null
                || !novel.getTranslator().getId().equals(translator.getId())) {
            return "redirect:/translator/novels";
        }

        model.addAttribute("novelId", novel.getId());
        model.addAttribute("novelTitle", novel.getTitle());
        model.addAttribute("novelSummary", novel.getSummary());
        model.addAttribute("novelCoverUrl", novel.getCoverUrl());
        model.addAttribute("novelGenres", novel.getGenres().stream().map(Genre::getName).toList());
        model.addAttribute("novelStatus", novel.getStatus().name());
        model.addAttribute("genres", genreRepository.findAll());
        return "translator/edit-novel";
    }

    @PostMapping("/novels/{novelId}/edit")
    @Transactional
    public String updateNovel(@PathVariable Long novelId,
                              @RequestParam String title,
                              @RequestParam String description,
                              @RequestParam(value = "genres", required = false) String genresStr,
                              @RequestParam(value = "coverImage", required = false) MultipartFile coverImage,
                              @AuthenticationPrincipal CustomUserDetails userDetails) {
        User translator = resolveTranslator(userDetails);
        if (translator == null) return "redirect:/login";

        Novel novel = novelRepository.findById(novelId).orElse(null);
        if (novel == null || novel.getTranslator() == null
                || !novel.getTranslator().getId().equals(translator.getId())) {
            return "redirect:/translator/novels";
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
        return "redirect:/translator/novels";
    }

    private User resolveTranslator(CustomUserDetails userDetails) {
        if (userDetails != null) {
            return userRepository.findById(userDetails.getId()).orElse(null);
        }
        return null;
    }

    private double calculateAvgRating(List<Novel> novels) {
        List<Comment> allComments = commentRepository.findAll();
        return novels.stream()
                .flatMap(n -> allComments.stream()
                        .filter(c -> c.getNovel() != null && c.getNovel().getId().equals(n.getId()))
                        .map(Comment::getRatingStars))
                .filter(r -> r != null)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(4.5);
    }

    private Map<String, Object> toActivity(Notification n) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("avatar", "https://placehold.co/40x40/6366f1/ffffff?text=DG");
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
