package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.entity.AbuseReport;
import com.example.du_an_web_doc_truyen_chu.entity.Genre;
import com.example.du_an_web_doc_truyen_chu.entity.Novel;
import com.example.du_an_web_doc_truyen_chu.entity.User;
import com.example.du_an_web_doc_truyen_chu.repository.AbuseReportRepository;
import com.example.du_an_web_doc_truyen_chu.repository.GenreRepository;
import com.example.du_an_web_doc_truyen_chu.repository.NovelRepository;
import com.example.du_an_web_doc_truyen_chu.repository.UserRepository;
import com.example.du_an_web_doc_truyen_chu.repository.ViewStatRepository;
import com.example.du_an_web_doc_truyen_chu.service.ViewStatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final NovelRepository novelRepository;
    private final UserRepository userRepository;
    private final GenreRepository genreRepository;
    private final AbuseReportRepository abuseReportRepository;
    private final ViewStatService viewStatService;
    private final ViewStatRepository viewStatRepository;

    @GetMapping("/approval")
    @Transactional(readOnly = true)
    public String approvalDashboard(Model model) {
        List<Map<String, Object>> pendingRequests = novelRepository.findAll().stream()
                .filter(n -> n.getStatus() == Novel.NovelStatus.PENDING_APPROVAL || n.getStatus() == Novel.NovelStatus.REJECTED)
                .sorted((a, b) -> {
                    if (a.getUpdatedAt() == null && b.getUpdatedAt() == null) return 0;
                    if (a.getUpdatedAt() == null) return 1;
                    if (b.getUpdatedAt() == null) return -1;
                    return b.getUpdatedAt().compareTo(a.getUpdatedAt());
                })
                .map(n -> mapOf(
                        "id", n.getId(),
                        "coverUrl", n.getCoverUrl(),
                        "title", n.getTitle(),
                        "author", n.getAuthor() != null ? n.getAuthor().getUsername() : "Unknown",
                        "submissionDate", n.getUpdatedAt() != null ? n.getUpdatedAt().toLocalDate() : java.time.LocalDate.now(),
                        "type", "Novel",
                        "content", n.getSummary() == null ? "" : n.getSummary()
                ))
                .toList();

        model.addAttribute("pendingRequests", pendingRequests);
        model.addAttribute("pendingCount", pendingRequests.size());
        model.addAttribute("approvedToday", novelRepository.findAll().stream().filter(n -> n.getStatus() == Novel.NovelStatus.ONGOING || n.getStatus() == Novel.NovelStatus.COMPLETED).count());
        model.addAttribute("rejectedToday", novelRepository.findAll().stream().filter(n -> n.getStatus() == Novel.NovelStatus.REJECTED).count());

        return "admin/approval";
    }

    @GetMapping("/users")
    @Transactional(readOnly = true)
    public String userManagement(Model model) {
        List<Map<String, Object>> users = userRepository.findAll().stream().map(u -> mapOf(
                "id", u.getId(),
                "avatar", u.getAvatarUrl() == null ? "https://placehold.co/80x80/6366f1/ffffff?text=" + (u.getUsername() == null || u.getUsername().isEmpty() ? "U" : u.getUsername().substring(0, 1).toUpperCase()) : u.getAvatarUrl(),
                "username", u.getUsername(),
                "email", u.getEmail(),
                "role", switch (u.getRole()) {
                    case ADMIN -> "Admin";
                    case CREATOR -> "Author";
                    case READER -> "Reader";
                    case TRANSLATOR -> "Translator";
                },
                "status", u.getStatus() == User.UserStatus.ACTIVE ? "Active" : "Suspended",
                "joined", u.getCreatedAt() != null ? u.getCreatedAt().toLocalDate() : java.time.LocalDate.now(),
                "locked", u.getLockedUntil() != null && u.getLockedUntil().isAfter(java.time.LocalDateTime.now())
        )).toList();

        List<Map<String, Object>> reports = abuseReportRepository.findAll().stream().map(this::toSimpleReport).toList();

        model.addAttribute("users", users);
        model.addAttribute("reports", reports);
        model.addAttribute("totalUsers", users.size());
        model.addAttribute("activeUsers", users.stream().filter(u -> "Active".equals(u.get("status"))).count());
        model.addAttribute("suspendedUsers", users.stream().filter(u -> "Suspended".equals(u.get("status"))).count());
        model.addAttribute("openReports", reports.stream().filter(r -> "Open".equals(r.get("status"))).count());

        return "admin/users";
    }

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public String mainDashboard(Model model) {
        List<User> users = userRepository.findAll();
        List<Novel> novels = novelRepository.findAll();

        long activeUsers = users.stream().filter(u -> u.getStatus() == User.UserStatus.ACTIVE).count();
        long publishedCount = novels.stream().filter(n -> n.getStatus() == Novel.NovelStatus.ONGOING || n.getStatus() == Novel.NovelStatus.COMPLETED).count();
        long pendingCount = novels.stream().filter(n -> n.getStatus() == Novel.NovelStatus.PENDING_APPROVAL).count();

        long thisMonthUsers = users.stream().filter(u -> u.getCreatedAt() != null && u.getCreatedAt().getMonth() == java.time.LocalDate.now().getMonth() && u.getCreatedAt().getYear() == java.time.LocalDate.now().getYear()).count();
        long lastMonthUsers = users.stream().filter(u -> u.getCreatedAt() != null && u.getCreatedAt().getMonth() == java.time.LocalDate.now().minusMonths(1).getMonth() && u.getCreatedAt().getYear() == (java.time.LocalDate.now().getMonthValue() == 1 ? java.time.LocalDate.now().getYear() - 1 : java.time.LocalDate.now().getYear())).count();
        double usersTrend = lastMonthUsers == 0 ? (thisMonthUsers > 0 ? 100.0 : 0.0) : Math.round(((thisMonthUsers - lastMonthUsers) * 100.0 / lastMonthUsers) * 10.0) / 10.0;

        long thisMonthNovels = novels.stream().filter(n -> (n.getStatus() == Novel.NovelStatus.ONGOING || n.getStatus() == Novel.NovelStatus.COMPLETED) && n.getUpdatedAt() != null && n.getUpdatedAt().getMonth() == java.time.LocalDate.now().getMonth() && n.getUpdatedAt().getYear() == java.time.LocalDate.now().getYear()).count();
        long lastMonthNovels = novels.stream().filter(n -> (n.getStatus() == Novel.NovelStatus.ONGOING || n.getStatus() == Novel.NovelStatus.COMPLETED) && n.getUpdatedAt() != null && n.getUpdatedAt().getMonth() == java.time.LocalDate.now().minusMonths(1).getMonth() && n.getUpdatedAt().getYear() == (java.time.LocalDate.now().getMonthValue() == 1 ? java.time.LocalDate.now().getYear() - 1 : java.time.LocalDate.now().getYear())).count();
        double novelsTrend = lastMonthNovels == 0 ? (thisMonthNovels > 0 ? 100.0 : 0.0) : Math.round(((thisMonthNovels - lastMonthNovels) * 100.0 / lastMonthNovels) * 10.0) / 10.0;

        long dailyViews = viewStatService.getTodayViews();
        double viewsTrend = viewStatService.getViewsTrend();
        List<Long> monthlyViews = viewStatService.getMonthlyViewsLast12Months();

        model.addAttribute("activeUsers", activeUsers);
        model.addAttribute("activeUsersTrend", (usersTrend >= 0 ? "+" : "") + usersTrend + "%");
        model.addAttribute("novelsPublished", publishedCount);
        model.addAttribute("novelsTrend", (novelsTrend >= 0 ? "+" : "") + novelsTrend + "%");
        model.addAttribute("dailyViews", dailyViews);
        model.addAttribute("viewsTrend", (viewsTrend >= 0 ? "+" : "") + viewsTrend + "%");
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("monthlyViews", monthlyViews);

        long totalNovelCount = Math.max(1, novels.size());
        List<Map<String, Object>> genreDistribution = genreRepository.findAll().stream()
                .map(g -> mapOf(
                        "genre", g.getName(),
                        "count", g.getNovels().size(),
                        "color", g.getColor() != null ? g.getColor() : "bg-amber-400",
                        "pct", Math.round((g.getNovels().size() * 10000.0 / totalNovelCount)) / 100.0
                ))
                .toList();
        model.addAttribute("genreDistribution", genreDistribution);

        List<Map<String, Object>> recentLogs = abuseReportRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(8)
                .map(r -> mapOf(
                        "type", "flag",
                        "icon", "alert",
                        "message", "Abuse report " + r.getReasonCategory().name() + " on " + r.getTargetType().name() + " #" + r.getTargetId(),
                        "time", relativeTime(r.getCreatedAt()),
                        "priority", r.getStatus() == AbuseReport.ReportStatus.PENDING ? "High" : "Low"
                ))
                .toList();
        model.addAttribute("recentLogs", recentLogs);

        return "admin/dashboard";
    }

    @GetMapping("/reports")
    @Transactional(readOnly = true)
    public String reportsDashboard(Model model) {
        List<Map<String, Object>> allReports = abuseReportRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(this::toReportView)
                .toList();

        model.addAttribute("reports", allReports);
        model.addAttribute("openReports", allReports.stream().filter(r -> "Open".equals(r.get("status"))).count());
        model.addAttribute("dismissedReports", allReports.stream().filter(r -> "Dismissed".equals(r.get("status"))).count());
        model.addAttribute("totalReports", allReports.size());
        model.addAttribute("spamCount", allReports.stream().filter(r -> "Spam".equals(r.get("reason"))).count());
        model.addAttribute("toxicCount", allReports.stream().filter(r -> "Toxic Language".equals(r.get("reason"))).count());
        model.addAttribute("copyrightCount", allReports.stream().filter(r -> "Copyright Infringement".equals(r.get("reason"))).count());

        return "admin/reports";
    }

    @PostMapping("/api/reset-views")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> resetViewCounts() {
        List<Object[]> stats = viewStatRepository.sumViewCountPerNovel();
        Map<Long, Long> viewMap = new java.util.HashMap<>();
        for (Object[] row : stats) {
            Long novelId = (Long) row[0];
            Long total = (Long) row[1];
            viewMap.put(novelId, total);
        }
        int updated = 0;
        for (Novel novel : novelRepository.findAll()) {
            Long realViews = viewMap.getOrDefault(novel.getId(), 0L);
            if (!realViews.equals(novel.getViewCount())) {
                novel.setViewCount(realViews);
                novelRepository.save(novel);
                updated++;
            }
        }
        return ResponseEntity.ok(Map.of("success", true, "updated", updated));
    }

    @GetMapping("/genres")
    @Transactional(readOnly = true)
    public String genreManagement(Model model) {
        List<Map<String, Object>> genres = genreRepository.findAll().stream()
                .map(this::toGenreView)
                .toList();
        model.addAttribute("genres", genres);
        model.addAttribute("totalGenres", genres.size());
        model.addAttribute("totalNovelsInGenres", genres.stream().mapToInt(g -> (int) g.get("novelCount")).sum());
        return "admin/genres";
    }

    @PostMapping("/api/genres")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> createGenre(@RequestBody Map<String, String> request) {
        try {
            String name = request.get("name");
            String slug = request.get("slug");
            String description = request.get("description");
            String color = request.get("color");

            if (name == null || name.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Genre name is required"));
            }
            if (slug == null || slug.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Slug is required"));
            }

            Genre genre = Genre.builder()
                    .name(name.trim())
                    .slug(slug.trim())
                    .description(description != null ? description.trim() : "")
                    .color(color != null ? color.trim() : "bg-amber-400")
                    .build();

            genre = genreRepository.save(genre);
            return ResponseEntity.ok(toGenreView(genre));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Failed to create genre: " + e.getMessage()));
        }
    }

    @PutMapping("/api/genres/{id}")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> updateGenre(@PathVariable Integer id, @RequestBody Map<String, String> request) {
        try {
            Optional<Genre> genreOpt = genreRepository.findById(id);
            if (genreOpt.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Genre not found"));
            }

            Genre genre = genreOpt.get();
            String name = request.get("name");
            String slug = request.get("slug");
            String description = request.get("description");
            String color = request.get("color");

            if (name != null && !name.trim().isEmpty()) {
                genre.setName(name.trim());
            }
            if (slug != null && !slug.trim().isEmpty()) {
                genre.setSlug(slug.trim());
            }
            if (description != null) {
                genre.setDescription(description.trim());
            }
            if (color != null && !color.trim().isEmpty()) {
                genre.setColor(color.trim());
            }

            genre = genreRepository.save(genre);
            return ResponseEntity.ok(toGenreView(genre));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Failed to update genre: " + e.getMessage()));
        }
    }

    @DeleteMapping("/api/genres/{id}")
    @ResponseBody
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteGenre(@PathVariable Integer id) {
        try {
            Optional<Genre> genreOpt = genreRepository.findById(id);
            if (genreOpt.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Genre not found"));
            }

            genreRepository.deleteById(id);
            return ResponseEntity.ok(Map.of("success", true, "message", "Genre deleted successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Failed to delete genre: " + e.getMessage()));
        }
    }

    private Map<String, Object> toSimpleReport(AbuseReport r) {
        return mapOf(
                "id", r.getId(),
                "type", normalizeType(r.getTargetType()),
                "content", r.getDescription() == null ? "" : r.getDescription(),
                "reportedBy", r.getReporter() != null ? r.getReporter().getUsername() : "Unknown",
                "reason", normalizeReason(r.getReasonCategory()),
                "date", r.getCreatedAt().toLocalDate(),
                "status", r.getStatus() == AbuseReport.ReportStatus.PENDING ? "Open" : "Dismissed"
        );
    }

    private Map<String, Object> toReportView(AbuseReport r) {
        String reporter = r.getReporter() != null ? r.getReporter().getUsername() : "Unknown";
        return mapOf(
                "id", r.getId(),
                "type", normalizeType(r.getTargetType()),
                "content", r.getDescription() == null ? "" : r.getDescription(),
                "reportedBy", reporter,
                "reason", normalizeReason(r.getReasonCategory()),
                "date", r.getCreatedAt().toLocalDate(),
                "status", r.getStatus() == AbuseReport.ReportStatus.PENDING ? "Open" : "Dismissed",
                "targetUser", reporter,
                "targetAvatar", "https://placehold.co/32x32/6366f1/ffffff?text=" + (reporter.isEmpty() ? "U" : reporter.substring(0, 1).toUpperCase())
        );
    }

    private Map<String, Object> toGenreView(Genre g) {
        return mapOf(
                "id", g.getId(),
                "name", g.getName(),
                "slug", g.getSlug(),
                "description", g.getDescription() == null ? "" : g.getDescription(),
                "novelCount", g.getNovels().size(),
                "color", g.getColor() != null ? g.getColor() : "bg-amber-400"
        );
    }

    private String normalizeType(AbuseReport.ReportTargetType type) {
        return switch (type) {
            case COMMENT -> "Comment";
            case NOVEL -> "Novel";
            case CHAPTER -> "Chapter";
        };
    }

    private String normalizeReason(AbuseReport.ReportReason reason) {
        return switch (reason) {
            case SPAM -> "Spam";
            case COPYRIGHT -> "Copyright Infringement";
            case TOXIC_LANGUAGE -> "Toxic Language";
            case OTHER -> "Other";
        };
    }

    private String relativeTime(java.time.LocalDateTime dt) {
        var d = java.time.Duration.between(dt, java.time.LocalDateTime.now());
        if (d.toDays() > 0) return d.toDays() + " days ago";
        if (d.toHours() > 0) return d.toHours() + " hours ago";
        if (d.toMinutes() > 0) return d.toMinutes() + " minutes ago";
        return "just now";
    }

    private Map<String, Object> mapOf(Object... pairs) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
