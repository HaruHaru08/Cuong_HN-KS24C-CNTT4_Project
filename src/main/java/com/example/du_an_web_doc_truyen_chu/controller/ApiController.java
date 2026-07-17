package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.dto.UserProfileDTO;
import com.example.du_an_web_doc_truyen_chu.dto.UserRegisterDTO;
import com.example.du_an_web_doc_truyen_chu.entity.*;
import com.example.du_an_web_doc_truyen_chu.repository.*;
import com.example.du_an_web_doc_truyen_chu.security.CustomUserDetails;
import com.example.du_an_web_doc_truyen_chu.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Slf4j
public class ApiController {

    private final UserRepository userRepository;
    private final NovelRepository novelRepository;
    private final ChapterRepository chapterRepository;
    private final CommentRepository commentRepository;
    private final BookmarkRepository bookmarkRepository;
    private final ReadingHistoryRepository readingHistoryRepository;
    private final NotificationRepository notificationRepository;
    private final GenreRepository genreRepository;
    private final AbuseReportRepository abuseReportRepository;
    private final UserService userService;
    private final BookmarkService bookmarkService;
    private final CommentService commentService;
    private final NotificationService notificationService;
    private final FileStorageService fileStorageService;
    private final ViewStatService viewStatService;
    private final PasswordEncoder passwordEncoder;
    private final CommentLikeRepository commentLikeRepository;
    private final AuthenticationManager authenticationManager;

    private static final Map<String, PasswordResetToken> passwordResetTokens = new HashMap<>();

    @Data
    private static class PasswordResetToken {
        private String token;
        private String email;
        private LocalDateTime expiresAt;
    }

    private Map<String, Object> map(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    // ==================== AUTH ====================

    @PostMapping("/auth/register")
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody RegisterRequest req) {
        if (!req.getPassword().equals(req.getConfirmPassword())) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Passwords do not match"));
        }
        try {
            userService.registerNewUser(new UserRegisterDTO(req.getUsername(), req.getEmail(), req.getPassword(), req.getConfirmPassword()));
            return ResponseEntity.ok(map("success", true, "message", "Registration successful"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(map("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/auth/me")
    public ResponseEntity<Map<String, Object>> getCurrentUser(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("authenticated", false));
        User user = userRepository.findById(userDetails.getId()).orElse(null);
        if (user == null) return ResponseEntity.status(404).body(map("error", "User not found"));
        return ResponseEntity.ok(map(
                "authenticated", true,
                "id", user.getId(),
                "username", user.getUsername(),
                "email", user.getEmail(),
                "fullName", user.getFullName() != null ? user.getFullName() : "",
                "gender", user.getGender() != null ? user.getGender() : "",
                "dateOfBirth", user.getDateOfBirth() != null ? user.getDateOfBirth().toString() : "",
                "phoneNumber", user.getPhoneNumber() != null ? user.getPhoneNumber() : "",
                "bio", user.getBio() != null ? user.getBio() : "",
                "avatarUrl", user.getAvatarUrl() != null ? user.getAvatarUrl() : "",
                "role", user.getRole().name(),
                "status", user.getStatus().name()
        ));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest req, HttpServletRequest request) {
        if (req.getUsername() == null || req.getUsername().trim().isEmpty()
                || req.getPassword() == null || req.getPassword().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Username and password are required"));
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(req.getUsername().trim(), req.getPassword()));
            CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
            User user = userRepository.findById(userDetails.getId()).orElse(null);
            if (user == null) {
                return ResponseEntity.status(404).body(map("success", false, "message", "User not found"));
            }
            return ResponseEntity.ok(map(
                    "success", true,
                    "message", "Login successful",
                    "id", user.getId(),
                    "username", user.getUsername(),
                    "email", user.getEmail(),
                    "role", user.getRole().name(),
                    "avatarUrl", user.getAvatarUrl() != null ? user.getAvatarUrl() : ""
            ));
        } catch (Exception e) {
            return ResponseEntity.status(401).body(map("success", false, "message", "Invalid username or password"));
        }
    }

    @PostMapping("/auth/forgot-password")
    public ResponseEntity<Map<String, Object>> forgotPassword(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        if (email == null || email.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Email is required"));
        }
        Optional<User> userOpt = userRepository.findByEmail(email.trim().toLowerCase());
        if (userOpt.isEmpty()) {
            return ResponseEntity.ok(map("success", true, "message", "If the email exists, a reset link has been sent"));
        }
        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setToken(token);
        resetToken.setEmail(email.trim().toLowerCase());
        resetToken.setExpiresAt(LocalDateTime.now().plusMinutes(15));
        passwordResetTokens.put(token, resetToken);
        log.info("Password reset token for [{}]: {}", email, token);
        return ResponseEntity.ok(map("success", true, "message", "If the email exists, a reset link has been sent", "token", token));
    }

    @PostMapping("/auth/reset-password")
    public ResponseEntity<Map<String, Object>> resetPassword(@RequestBody Map<String, String> body) {
        String token = body.get("token");
        String newPassword = body.get("newPassword");
        if (token == null || token.trim().isEmpty() || newPassword == null || newPassword.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Token and new password are required"));
        }
        if (newPassword.length() < 6) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Password must be at least 6 characters"));
        }
        PasswordResetToken resetToken = passwordResetTokens.get(token.trim());
        if (resetToken == null) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Invalid or expired token"));
        }
        if (LocalDateTime.now().isAfter(resetToken.getExpiresAt())) {
            passwordResetTokens.remove(token.trim());
            return ResponseEntity.badRequest().body(map("success", false, "message", "Token has expired"));
        }
        Optional<User> userOpt = userRepository.findByEmail(resetToken.getEmail());
        if (userOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "User not found"));
        }
        User user = userOpt.get();
        user.setPassword(passwordEncoder.encode(newPassword.trim()));
        userRepository.save(user);
        passwordResetTokens.remove(token.trim());
        log.info("Password reset successfully for [{}]", user.getUsername());
        return ResponseEntity.ok(map("success", true, "message", "Password has been reset successfully"));
    }

    // ==================== HOME ====================

    @GetMapping("/home")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> home() {
        List<Novel> all = novelRepository.findAll().stream()
                .filter(n -> n.getStatus() == Novel.NovelStatus.ONGOING || n.getStatus() == Novel.NovelStatus.COMPLETED)
                .toList();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("featured", all.stream().sorted(Comparator.comparingLong((Novel n) -> n.getViewCount() == null ? 0L : n.getViewCount()).reversed()).limit(4).map(this::toNovelSummary).toList());
        data.put("newUpdates", all.stream().sorted(Comparator.comparing(Novel::getUpdatedAt).reversed()).limit(8).map(this::toNovelSummary).toList());
        data.put("mostViewed", all.stream().sorted(Comparator.comparingLong((Novel n) -> n.getViewCount() == null ? 0L : n.getViewCount()).reversed()).limit(8).map(this::toNovelSummary).toList());
        data.put("rankings", all.stream().sorted(Comparator.comparingLong((Novel n) -> n.getViewCount() == null ? 0L : n.getViewCount()).reversed()).limit(10).map(this::toRankItem).toList());
        data.put("genres", genreRepository.findAll().stream().map(g -> map("id", g.getId(), "name", g.getName(), "slug", g.getSlug())).toList());
        return ResponseEntity.ok(data);
    }

    // ==================== NOVELS ====================

    @GetMapping("/novels")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> listNovels(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) List<String> categories,
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "0") int minChapters,
            @RequestParam(defaultValue = "5000") int maxChapters,
            @RequestParam(defaultValue = "0") long minViews,
            @RequestParam(defaultValue = "10000000") long maxViews,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {

        String qLower = q.trim().toLowerCase();
        List<String> cats = categories == null ? List.of() : categories;

        List<Novel> filtered = novelRepository.findAll().stream()
                .filter(n -> n.getStatus() == Novel.NovelStatus.ONGOING || n.getStatus() == Novel.NovelStatus.COMPLETED)
                .filter(n -> qLower.isEmpty() || n.getTitle().toLowerCase().contains(qLower)
                        || (n.getAuthor() != null && n.getAuthor().getUsername().toLowerCase().contains(qLower)))
                .filter(n -> cats.isEmpty() || n.getGenres().stream().anyMatch(g -> cats.contains(g.getName())))
                .filter(n -> status.equals("all") || (n.getStatus().name().equalsIgnoreCase(status)))
                .filter(n -> {
                    int chCount = n.getChapters() == null ? 0 : n.getChapters().size();
                    return chCount >= minChapters && chCount <= maxChapters;
                })
                .filter(n -> (n.getViewCount() == null ? 0L : n.getViewCount()) >= minViews
                        && (n.getViewCount() == null ? 0L : n.getViewCount()) <= maxViews)
                .sorted(switch (sort) {
                    case "views" -> Comparator.comparingLong((Novel n) -> n.getViewCount() == null ? 0L : n.getViewCount()).reversed();
                    case "title" -> Comparator.comparing(Novel::getTitle, String.CASE_INSENSITIVE_ORDER);
                    default -> Comparator.comparing(Novel::getUpdatedAt).reversed();
                })
                .toList();

        int total = filtered.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) total / size));
        int safePage = Math.max(1, Math.min(page, totalPages));
        int from = (safePage - 1) * size;
        int to = Math.min(from + size, total);
        List<Map<String, Object>> items = from >= total ? List.of() : filtered.subList(from, to).stream().map(this::toNovelSummary).toList();

        return ResponseEntity.ok(map(
                "items", items,
                "currentPage", safePage,
                "totalPages", totalPages,
                "totalItems", total
        ));
    }

    @GetMapping("/novels/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> novelDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        Optional<Novel> opt = novelRepository.findById(id);
        if (opt.isEmpty()) return ResponseEntity.status(404).body(map("error", "Novel not found"));
        Novel novel = opt.get();
        if (novel.getStatus() != Novel.NovelStatus.ONGOING && novel.getStatus() != Novel.NovelStatus.COMPLETED) {
            return ResponseEntity.status(404).body(map("error", "Novel not found"));
        }

        boolean isBookmarked = userDetails != null && bookmarkService.isBookmarked(userDetails.getId(), id);

        List<Chapter> published = novel.getChapters().stream()
                .filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                .sorted(Comparator.comparingInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()))
                .toList();

        List<Comment> comments = commentRepository.findByNovelIdAndStatusOrderByCreatedAtDesc(id, Comment.CommentStatus.APPROVED);
        double avgRating = comments.stream().map(Comment::getRatingStars).filter(Objects::nonNull).mapToInt(Integer::intValue).average().orElse(4.5);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", novel.getId());
        data.put("title", novel.getTitle());
        data.put("slug", novel.getSlug());
        data.put("coverUrl", novel.getCoverUrl());
        data.put("summary", novel.getSummary());
        data.put("status", novel.getStatus().name());
        data.put("viewCount", novel.getViewCount());
        data.put("rating", Math.round(avgRating * 10.0) / 10.0);
        data.put("author", novel.getAuthor() != null ? map("id", novel.getAuthor().getId(), "username", novel.getAuthor().getUsername()) : null);
        data.put("translator", novel.getTranslator() != null ? map("id", novel.getTranslator().getId(), "username", novel.getTranslator().getUsername()) : null);
        data.put("genres", novel.getGenres().stream().<Map<String, Object>>map(g -> map("id", g.getId(), "name", g.getName())).toList());
        data.put("chapterCount", published.size());
        data.put("chapters", published.stream().<Map<String, Object>>map(ch -> map("id", ch.getId(), "number", ch.getChapterNumber(), "title", ch.getTitle())).toList());
        data.put("commentCount", comments.stream().filter(c -> c.getParent() == null).count());
        data.put("isBookmarked", isBookmarked);
        data.put("createdAt", novel.getCreatedAt());
        data.put("updatedAt", novel.getUpdatedAt());

        return ResponseEntity.ok(data);
    }

    @GetMapping("/novels/{id}/chapters")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> novelChapters(@PathVariable Long id) {
        Optional<Novel> opt = novelRepository.findById(id);
        if (opt.isEmpty()) return ResponseEntity.status(404).body(map("error", "Novel not found"));
        Novel novel = opt.get();
        if (novel.getStatus() != Novel.NovelStatus.ONGOING && novel.getStatus() != Novel.NovelStatus.COMPLETED) {
            return ResponseEntity.status(404).body(map("error", "Novel not found"));
        }
        List<Chapter> published = novel.getChapters().stream()
                .filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                .sorted(Comparator.comparingInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()))
                .toList();
        return ResponseEntity.ok(map(
                "novelId", id,
                "novelTitle", novel.getTitle(),
                "chapterCount", published.size(),
                "chapters", published.stream().<Map<String, Object>>map(ch -> map("id", ch.getId(), "number", ch.getChapterNumber(), "title", ch.getTitle())).toList()
        ));
    }

    @GetMapping("/chapters/{chapterId}")
    @Transactional
    public ResponseEntity<Map<String, Object>> chapterContent(@PathVariable Long chapterId) {
        Optional<Chapter> opt = chapterRepository.findById(chapterId);
        if (opt.isEmpty()) return ResponseEntity.status(404).body(map("error", "Chapter not found"));
        Chapter ch = opt.get();
        novelRepository.incrementViewCount(ch.getNovel().getId());
        viewStatService.recordView(ch.getNovel());

        List<Chapter> published = ch.getNovel().getChapters().stream()
                .filter(c -> c.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                .sorted(Comparator.comparingInt(c -> c.getChapterNumber() == null ? 0 : c.getChapterNumber()))
                .toList();
        int idx = published.stream().map(Chapter::getId).toList().indexOf(chapterId);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", ch.getId());
        data.put("chapterNumber", ch.getChapterNumber());
        data.put("title", ch.getTitle());
        data.put("content", ch.getContent());
        data.put("novelId", ch.getNovel().getId());
        data.put("novelTitle", ch.getNovel().getTitle());
        data.put("chapterCount", published.size());
        data.put("currentChapterIndex", idx + 1);
        data.put("previousChapterId", idx > 0 ? published.get(idx - 1).getId() : null);
        data.put("nextChapterId", idx >= 0 && idx < published.size() - 1 ? published.get(idx + 1).getId() : null);
        return ResponseEntity.ok(data);
    }

    @GetMapping("/search")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> search(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) List<String> categories,
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return listNovels(q, categories, status, 0, 5000, 0, 10000000, sort, page, size);
    }

    // ==================== BOOKMARKS ====================

    @PostMapping("/novels/{id}/bookmark")
    @Transactional
    public ResponseEntity<Map<String, Object>> toggleBookmark(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false, "message", "Login required"));
        return ResponseEntity.ok(bookmarkService.toggleBookmark(userDetails.getId(), id));
    }

    @GetMapping("/library/bookmarks")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> getBookmarks(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("error", "Login required"));
        List<ReadingHistory> histories = readingHistoryRepository.findByUserIdOrderByUpdatedAtDesc(userDetails.getId());
        Map<Long, ReadingHistory> latestByNovel = histories.stream().collect(Collectors.toMap(h -> h.getNovel().getId(), h -> h, (a, b) -> a.getUpdatedAt().isAfter(b.getUpdatedAt()) ? a : b));

        List<Map<String, Object>> bookmarks = bookmarkRepository.findByUserIdOrderByCreatedAtDesc(userDetails.getId()).stream()
                .map(b -> {
                    var novel = b.getNovel();
                    ReadingHistory rh = latestByNovel.get(novel.getId());
                    int readCh = rh != null && rh.getChapter() != null && rh.getChapter().getChapterNumber() != null ? rh.getChapter().getChapterNumber() : 0;
                    return map("novelId", novel.getId(), "title", novel.getTitle(), "coverUrl", novel.getCoverUrl(),
                            "author", novel.getAuthor() != null ? novel.getAuthor().getUsername() : "Unknown",
                            "totalChapters", novel.getChapters() != null ? novel.getChapters().size() : 0,
                            "readChapters", readCh, "createdAt", b.getCreatedAt());
                }).toList();
        return ResponseEntity.ok(map("bookmarks", bookmarks, "count", bookmarks.size()));
    }

    @PostMapping("/library/bookmarks/{novelId}/remove")
    @Transactional
    public ResponseEntity<Map<String, Object>> removeBookmark(@PathVariable Long novelId, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        if (bookmarkRepository.existsByUserIdAndNovelId(userDetails.getId(), novelId)) {
            bookmarkRepository.deleteByUserIdAndNovelId(userDetails.getId(), novelId);
            return ResponseEntity.ok(map("success", true, "message", "Bookmark removed"));
        }
        return ResponseEntity.ok(map("success", true, "message", "Bookmark already removed"));
    }

    // ==================== READING HISTORY ====================

    @GetMapping("/library/history")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> getHistory(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("error", "Login required"));
        List<Map<String, Object>> history = readingHistoryRepository.findByUserIdOrderByUpdatedAtDesc(userDetails.getId()).stream()
                .limit(50)
                .<Map<String, Object>>map(h -> map("id", h.getId(), "novelId", h.getNovel().getId(), "novelTitle", h.getNovel().getTitle(),
                        "coverUrl", h.getNovel().getCoverUrl(),
                        "chapterId", h.getChapter() != null ? h.getChapter().getId() : null,
                        "chapterNumber", h.getChapter() != null ? h.getChapter().getChapterNumber() : 0,
                        "chapterTitle", h.getChapter() != null ? h.getChapter().getTitle() : "",
                        "progress", h.getProgressPercentage() != null ? Math.round(h.getProgressPercentage()) : 0,
                        "updatedAt", h.getUpdatedAt()))
                .toList();
        return ResponseEntity.ok(map("history", history, "count", history.size()));
    }

    @PostMapping("/reader/progress")
    @Transactional
    public ResponseEntity<Map<String, Object>> saveProgress(
            @RequestParam Long chapterId, @RequestParam int progress,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("saved", false));
        Optional<Chapter> chOpt = chapterRepository.findById(chapterId);
        if (chOpt.isEmpty()) return ResponseEntity.badRequest().body(map("saved", false, "message", "Chapter not found"));
        Chapter ch = chOpt.get();
        int p = Math.max(0, Math.min(100, progress));
        ReadingHistory history = readingHistoryRepository.findByUserIdAndNovelId(userDetails.getId(), ch.getNovel().getId())
                .orElseGet(() -> ReadingHistory.builder().user(userRepository.findById(userDetails.getId()).orElseThrow()).novel(ch.getNovel()).build());
        history.setChapter(ch);
        history.setProgressPercentage((double) p);
        readingHistoryRepository.save(history);
        return ResponseEntity.ok(map("saved", true, "progress", p));
    }

    @DeleteMapping("/library/history/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteHistoryItem(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        ReadingHistory history = readingHistoryRepository.findById(id).orElse(null);
        if (history == null || history.getUser() == null || !history.getUser().getId().equals(userDetails.getId())) {
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your history item"));
        }
        readingHistoryRepository.deleteById(id);
        return ResponseEntity.ok(map("success", true));
    }

    @DeleteMapping("/library/history")
    @Transactional
    public ResponseEntity<Map<String, Object>> clearHistory(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        readingHistoryRepository.findByUserIdOrderByUpdatedAtDesc(userDetails.getId())
                .forEach(h -> readingHistoryRepository.deleteById(h.getId()));
        return ResponseEntity.ok(map("success", true));
    }

    // ==================== COMMENTS ====================

    @PostMapping("/novels/{id}/comments")
    @Transactional
    public ResponseEntity<Map<String, Object>> addComment(@PathVariable Long id, @RequestBody CommentRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false, "message", "Login required"));
        if (req.getContent() == null || req.getContent().trim().isEmpty())
            return ResponseEntity.badRequest().body(map("success", false, "message", "Content required"));
        Comment c = commentService.addComment(userDetails.getId(), id, req.getContent(), req.getRating());
        return ResponseEntity.ok(map("success", true, "commentId", c.getId()));
    }

    @PostMapping("/novels/{id}/replies")
    @Transactional
    public ResponseEntity<Map<String, Object>> addReply(@PathVariable Long id, @RequestBody ReplyRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false, "message", "Login required"));
        if (req.getContent() == null || req.getContent().trim().isEmpty())
            return ResponseEntity.badRequest().body(map("success", false, "message", "Content required"));
        Comment reply = commentService.addReply(userDetails.getId(), id, req.getParentId(), req.getContent());
        return ResponseEntity.ok(map("success", true, "replyId", reply.getId()));
    }

    @GetMapping("/novels/{id}/comments")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> getComments(@PathVariable Long id, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal CustomUserDetails userDetails) {
        List<Comment> all = commentRepository.findByNovelIdAndStatusOrderByCreatedAtDesc(id, Comment.CommentStatus.APPROVED);
        List<Comment> roots = all.stream().filter(c -> c.getParent() == null).toList();
        int total = roots.size();
        int from = Math.min((page - 1) * size, total);
        int to = Math.min(from + size, total);
        List<Map<String, Object>> items = roots.subList(from, to).stream().<Map<String, Object>>map(c -> toCommentMap(c, all, userDetails != null ? userDetails.getId() : null)).toList();
        return ResponseEntity.ok(map("comments", items, "total", total, "page", page, "totalPages", Math.max(1, (int) Math.ceil((double) total / size))));
    }

    @DeleteMapping("/comments/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteComment(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Comment comment = commentRepository.findById(id).orElse(null);
        if (comment == null) return ResponseEntity.status(404).body(map("success", false, "message", "Comment not found"));
        boolean isOwner = comment.getUser() != null && comment.getUser().getId().equals(userDetails.getId());
        boolean isAdmin = userRepository.findById(userDetails.getId()).map(u -> u.getRole() == User.UserRole.ADMIN).orElse(false);
        if (!isOwner && !isAdmin) {
            return ResponseEntity.status(403).body(map("success", false, "message", "Not authorized"));
        }
        commentRepository.deleteById(id);
        return ResponseEntity.ok(map("success", true));
    }

    @PutMapping("/comments/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateComment(@PathVariable Long id, @RequestBody CommentRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Comment comment = commentRepository.findById(id).orElse(null);
        if (comment == null) return ResponseEntity.status(404).body(map("success", false, "message", "Comment not found"));
        boolean isOwner = comment.getUser() != null && comment.getUser().getId().equals(userDetails.getId());
        boolean isAdmin = userRepository.findById(userDetails.getId()).map(u -> u.getRole() == User.UserRole.ADMIN).orElse(false);
        if (!isOwner && !isAdmin) {
            return ResponseEntity.status(403).body(map("success", false, "message", "Not authorized"));
        }
        if (req.getContent() == null || req.getContent().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Content cannot be empty"));
        }
        comment.setContent(req.getContent().trim());
        if (req.getRating() != null && isOwner) {
            comment.setRatingStars(Math.max(1, Math.min(5, req.getRating())));
        }
        commentRepository.save(comment);
        return ResponseEntity.ok(map("success", true, "message", "Comment updated"));
    }

    @PostMapping("/comments/{id}/like")
    @Transactional
    public ResponseEntity<Map<String, Object>> likeComment(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Comment comment = commentRepository.findById(id).orElse(null);
        if (comment == null) return ResponseEntity.status(404).body(map("success", false, "message", "Comment not found"));

        boolean exists = commentLikeRepository.existsByUserIdAndCommentId(userDetails.getId(), id);
        if (exists) {
            commentLikeRepository.deleteByUserIdAndCommentId(userDetails.getId(), id);
        } else {
            User user = userRepository.findById(userDetails.getId()).orElseThrow();
            CommentLike like = CommentLike.builder().user(user).comment(comment).build();
            commentLikeRepository.save(like);
        }
        long totalLikes = commentLikeRepository.countByCommentId(id);
        return ResponseEntity.ok(map("success", true, "likes", totalLikes, "liked", !exists));
    }

    // ==================== PROFILE ====================

    @GetMapping("/profile")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> getProfile(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("error", "Login required"));
        User user = userRepository.findById(userDetails.getId()).orElseThrow();
        return ResponseEntity.ok(map(
                "id", user.getId(), "username", user.getUsername(), "email", user.getEmail(),
                "fullName", user.getFullName() != null ? user.getFullName() : "",
                "gender", user.getGender() != null ? user.getGender() : "",
                "dateOfBirth", user.getDateOfBirth() != null ? user.getDateOfBirth().toString() : "",
                "phoneNumber", user.getPhoneNumber() != null ? user.getPhoneNumber() : "",
                "bio", user.getBio() != null ? user.getBio() : "",
                "avatarUrl", user.getAvatarUrl() != null ? user.getAvatarUrl() : "",
                "role", user.getRole().name(), "status", user.getStatus().name(),
                "createdAt", user.getCreatedAt()
        ));
    }

    @PutMapping("/profile")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateProfile(@Valid @RequestBody UserProfileDTO dto, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        try {
            userService.updateProfile(userDetails.getId(), dto);
            return ResponseEntity.ok(map("success", true, "message", "Profile updated"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(map("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/profile/avatar")
    @Transactional
    public ResponseEntity<Map<String, Object>> uploadAvatar(
            @RequestParam("avatarFile") org.springframework.web.multipart.MultipartFile file,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        try {
            String path = fileStorageService.storeFile(file);
            userService.updateAvatarUrl(userDetails.getId(), path);
            return ResponseEntity.ok(map("success", true, "avatarUrl", path));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(map("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/profile/change-password")
    @Transactional
    public ResponseEntity<Map<String, Object>> changePassword(@RequestBody ChangePasswordRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        User user = userRepository.findById(userDetails.getId()).orElseThrow();
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPassword()))
            return ResponseEntity.badRequest().body(map("success", false, "message", "Current password is incorrect"));
        if (req.getNewPassword() == null || req.getNewPassword().length() < 6)
            return ResponseEntity.badRequest().body(map("success", false, "message", "New password must be at least 6 characters"));
        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(user);
        return ResponseEntity.ok(map("success", true, "message", "Password changed"));
    }

    @DeleteMapping("/profile")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteProfile(@RequestBody Map<String, String> body, @AuthenticationPrincipal CustomUserDetails userDetails, HttpServletRequest request) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false, "message", "Login required"));
        String password = body.get("password");
        if (password == null || password.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Password is required to delete account"));
        }
        User user = userRepository.findById(userDetails.getId()).orElseThrow();
        if (!passwordEncoder.matches(password, user.getPassword())) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Incorrect password"));
        }
        userRepository.deleteById(user.getId());
        request.getSession().invalidate();
        return ResponseEntity.ok(map("success", true, "message", "Account deleted successfully"));
    }

    // ==================== NOTIFICATIONS ====================

    @GetMapping("/notifications")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> getNotifications(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("error", "Login required"));
        List<Map<String, Object>> notifs = notificationRepository.findByUserIdOrderByCreatedAtDesc(userDetails.getId()).stream()
                .<Map<String, Object>>map(n -> {
                    String type = switch (n.getType()) {
                        case STORY_UPDATE -> "update";
                        case COMMENT_REPLY -> "social";
                        case SYSTEM_ALERT, APPROVAL_STATUS -> "system";
                        case REPORT_STATUS -> "report";
                    };
                    String icon = switch (n.getType()) {
                        case STORY_UPDATE -> "book";
                        case COMMENT_REPLY -> "chat";
                        case SYSTEM_ALERT, APPROVAL_STATUS -> "heart";
                        case REPORT_STATUS -> "flag";
                    };
                    String message = n.getMessage();
                    if (message == null || message.isEmpty()) {
                        message = n.getTitle() != null ? n.getTitle() : "Notification";
                    }
                    String link = n.getRedirectUrl() != null ? n.getRedirectUrl() : "/notifications";
                    return map(
                            "id", n.getId(),
                            "type", type,
                            "icon", icon,
                            "message", message,
                            "time", humanizeTime(n.getCreatedAt()),
                            "unread", !n.isRead(),
                            "link", link
                    );
                })
                .toList();
        long unread = notifs.stream().filter(n -> (boolean) n.get("unread")).count();
        return ResponseEntity.ok(map("notifications", notifs, "unreadCount", unread, "totalCount", notifs.size()));
    }

    private String humanizeTime(java.time.LocalDateTime createdAt) {
        java.time.Duration duration = java.time.Duration.between(createdAt, java.time.LocalDateTime.now());
        long minutes = Math.max(0, duration.toMinutes());
        if (minutes < 1) return "just now";
        if (minutes < 60) return minutes + " minutes ago";
        long hours = duration.toHours();
        if (hours < 24) return hours + " hours ago";
        long days = duration.toDays();
        return days + " days ago";
    }

    @GetMapping("/notifications/unread-count")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> unreadCount(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("count", 0));
        return ResponseEntity.ok(map("count", notificationService.countUnread(userDetails.getId())));
    }

    @PostMapping("/notifications/{id}/read")
    @Transactional
    public ResponseEntity<Map<String, Object>> markRead(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        notificationService.markAsRead(userDetails.getId(), id);
        return ResponseEntity.ok(map("success", true));
    }

    @PostMapping("/notifications/read-all")
    @Transactional
    public ResponseEntity<Map<String, Object>> markAllRead(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        notificationService.markAllAsRead(userDetails.getId());
        return ResponseEntity.ok(map("success", true));
    }

    @DeleteMapping("/notifications/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteNotification(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Notification notif = notificationRepository.findById(id).orElse(null);
        if (notif == null || notif.getUser() == null || !notif.getUser().getId().equals(userDetails.getId())) {
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your notification"));
        }
        notificationRepository.deleteById(id);
        return ResponseEntity.ok(map("success", true));
    }

    @DeleteMapping("/notifications")
    @Transactional
    public ResponseEntity<Map<String, Object>> clearNotifications(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        notificationRepository.findByUserIdOrderByCreatedAtDesc(userDetails.getId())
                .forEach(n -> notificationRepository.deleteById(n.getId()));
        return ResponseEntity.ok(map("success", true));
    }

    // ==================== ADMIN ====================

    @GetMapping("/admin/dashboard")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> adminDashboard(@AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        List<User> users = userRepository.findAll();
        List<Novel> novels = novelRepository.findAll();
        long totalViews = novels.stream().mapToLong(n -> n.getViewCount() == null ? 0L : n.getViewCount()).sum();
        return ResponseEntity.ok(map(
                "activeUsers", users.stream().filter(u -> u.getStatus() == User.UserStatus.ACTIVE).count(),
                "totalUsers", (long) users.size(),
                "totalNovels", (long) novels.size(),
                "pendingApprovals", novels.stream().filter(n -> n.getStatus() == Novel.NovelStatus.PENDING_APPROVAL).count(),
                "totalViews", totalViews,
                "totalReports", (long) abuseReportRepository.findAll().size(),
                "openReports", abuseReportRepository.findAll().stream().filter(r -> r.getStatus() == AbuseReport.ReportStatus.PENDING).count()
        ));
    }

    @GetMapping("/admin/users")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> adminUsers(@AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return ResponseEntity.status(denied.getStatusCode().value()).body(List.of());
        return ResponseEntity.ok(userRepository.findAll().stream().<Map<String, Object>>map(u -> map(
                "id", u.getId(), "username", u.getUsername(), "email", u.getEmail(),
                "role", u.getRole().name(), "status", u.getStatus().name(),
                "createdAt", u.getCreatedAt()
        )).toList());
    }

    @PutMapping("/admin/users/{id}/suspend")
    @Transactional
    public ResponseEntity<Map<String, Object>> suspendUser(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        User user = userRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
        user.setStatus(User.UserStatus.SUSPENDED);
        userRepository.save(user);
        return ResponseEntity.ok(map("success", true, "message", "User suspended"));
    }

    @PutMapping("/admin/users/{id}/activate")
    @Transactional
    public ResponseEntity<Map<String, Object>> activateUser(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        User user = userRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
        user.setStatus(User.UserStatus.ACTIVE);
        userRepository.save(user);
        return ResponseEntity.ok(map("success", true, "message", "User activated"));
    }

    @PutMapping("/admin/users/{id}/unlock")
    @Transactional
    public ResponseEntity<Map<String, Object>> unlockUser(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        User user = userRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
        user.setStatus(User.UserStatus.ACTIVE);
        user.setLockedUntil(null);
        user.setFailedLoginAttempts(0);
        userRepository.save(user);
        return ResponseEntity.ok(map("success", true, "message", "User unlocked"));
    }

    @PutMapping("/admin/users/{id}/role")
    @Transactional
    public ResponseEntity<Map<String, Object>> changeUserRole(@PathVariable Long id, @RequestBody Map<String, String> body, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        User user = userRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
        String role = body.get("role");
        if (role == null || role.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Role is required"));
        }
        try {
            user.setRole(User.UserRole.valueOf(role.toUpperCase()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Invalid role: " + role));
        }
        userRepository.save(user);
        return ResponseEntity.ok(map("success", true, "message", "Role changed to " + role));
    }

    @DeleteMapping("/admin/users/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteUser(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        User user = userRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (user.getRole() == User.UserRole.ADMIN) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Cannot delete admin account"));
        }
        userRepository.deleteById(id);
        return ResponseEntity.ok(map("success", true, "message", "User deleted successfully"));
    }

    @GetMapping("/admin/novels/pending")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> pendingNovels(@AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return ResponseEntity.status(denied.getStatusCode().value()).body(List.of());
        return ResponseEntity.ok(novelRepository.findAll().stream()
                .filter(n -> n.getStatus() == Novel.NovelStatus.PENDING_APPROVAL || n.getStatus() == Novel.NovelStatus.REJECTED)
                .sorted((a, b) -> b.getUpdatedAt().compareTo(a.getUpdatedAt()))
                .<Map<String, Object>>map(n -> map("id", n.getId(), "title", n.getTitle(), "author", n.getAuthor() != null ? n.getAuthor().getUsername() : "Unknown",
                        "status", n.getStatus().name(), "coverUrl", n.getCoverUrl(), "summary", n.getSummary() != null ? n.getSummary() : "",
                        "updatedAt", n.getUpdatedAt()))
                .toList());
    }

    @PutMapping("/admin/novels/{id}/approve")
    @Transactional
    public ResponseEntity<Map<String, Object>> approveNovel(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        Novel novel = novelRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Novel not found"));
        novel.setStatus(Novel.NovelStatus.ONGOING);
        novelRepository.save(novel);
        notificationService.notifyApprovalStatus(novel.getAuthor(), novel, true);
        return ResponseEntity.ok(map("success", true, "message", "Novel approved"));
    }

    @PutMapping("/admin/novels/{id}/reject")
    @Transactional
    public ResponseEntity<Map<String, Object>> rejectNovel(@PathVariable Long id, @RequestBody Map<String, String> body, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        Novel novel = novelRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Novel not found"));
        novel.setStatus(Novel.NovelStatus.REJECTED);
        novel.setRejectionReason(body.getOrDefault("reason", "No reason provided"));
        novelRepository.save(novel);
        notificationService.notifyApprovalStatus(novel.getAuthor(), novel, false);
        return ResponseEntity.ok(map("success", true, "message", "Novel rejected"));
    }

    @GetMapping("/admin/genres")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> adminGenres(@AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return ResponseEntity.status(denied.getStatusCode().value()).body(List.of());
        return ResponseEntity.ok(genreRepository.findAll().stream()
                .<Map<String, Object>>map(g -> map("id", g.getId(), "name", g.getName(), "slug", g.getSlug(),
                        "description", g.getDescription() != null ? g.getDescription() : "",
                        "novelCount", g.getNovels().size()))
                .toList());
    }

    @PostMapping("/admin/genres")
    @Transactional
    public ResponseEntity<Map<String, Object>> createGenre(@RequestBody Map<String, String> body, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        Genre g = Genre.builder().name(body.get("name")).slug(body.get("slug")).description(body.getOrDefault("description", "")).build();
        genreRepository.save(g);
        return ResponseEntity.ok(map("success", true, "id", g.getId()));
    }

    @PutMapping("/admin/genres/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateGenre(@PathVariable Integer id, @RequestBody Map<String, String> body, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        Genre g = genreRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Genre not found"));
        g.setName(body.getOrDefault("name", g.getName()));
        g.setSlug(body.getOrDefault("slug", g.getSlug()));
        g.setDescription(body.getOrDefault("description", g.getDescription()));
        genreRepository.save(g);
        return ResponseEntity.ok(map("success", true));
    }

    @DeleteMapping("/admin/genres/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteGenre(@PathVariable Integer id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        genreRepository.deleteById(id);
        return ResponseEntity.ok(map("success", true));
    }

    @GetMapping("/admin/reports")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> adminReports(@AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return ResponseEntity.status(denied.getStatusCode().value()).body(List.of());
        return ResponseEntity.ok(abuseReportRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .<Map<String, Object>>map(r -> map("id", r.getId(), "targetType", r.getTargetType().name(), "targetId", r.getTargetId(),
                        "reason", r.getReasonCategory().name(), "description", r.getDescription() != null ? r.getDescription() : "",
                        "status", r.getStatus().name(),
                        "reporter", r.getReporter() != null ? r.getReporter().getUsername() : "Unknown",
                        "createdAt", r.getCreatedAt()))
                .toList());
    }

    @PutMapping("/admin/reports/{id}/resolve")
    @Transactional
    public ResponseEntity<Map<String, Object>> resolveReport(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        AbuseReport r = abuseReportRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Report not found"));
        r.setStatus(AbuseReport.ReportStatus.RESOLVED);
        abuseReportRepository.save(r);
        notificationService.notifyReportStatus(r.getReporter(), r, true);
        return ResponseEntity.ok(map("success", true));
    }

    @PutMapping("/admin/reports/{id}/dismiss")
    @Transactional
    public ResponseEntity<Map<String, Object>> dismissReport(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        ResponseEntity<Map<String, Object>> denied = requireRole(userDetails, User.UserRole.ADMIN);
        if (denied != null) return denied;
        AbuseReport r = abuseReportRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Report not found"));
        r.setStatus(AbuseReport.ReportStatus.DISMISSED);
        abuseReportRepository.save(r);
        notificationService.notifyReportStatus(r.getReporter(), r, false);
        return ResponseEntity.ok(map("success", true));
    }

    // ==================== AUTHOR ====================

    @GetMapping("/author/dashboard")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> authorDashboard(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("error", "Login required"));
        List<Novel> novels = novelRepository.findAll().stream()
                .filter(n -> n.getAuthor() != null && n.getAuthor().getId().equals(userDetails.getId())).toList();
        long totalViews = novels.stream().mapToLong(n -> n.getViewCount() == null ? 0L : n.getViewCount()).sum();
        long totalReviews = commentRepository.findAll().stream()
                .filter(c -> c.getNovel() != null && c.getNovel().getAuthor() != null && c.getNovel().getAuthor().getId().equals(userDetails.getId())).count();
        return ResponseEntity.ok(map(
                "totalViews", totalViews, "subscribers", Math.max(0, totalViews / 10),
                "totalReviews", totalReviews, "points", totalViews / 5 + totalReviews * 10,
                "novelCount", (long) novels.size()
        ));
    }

    @GetMapping("/author/novels")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> authorNovels(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(List.of());
        return ResponseEntity.ok(novelRepository.findAll().stream()
                .filter(n -> n.getAuthor() != null && n.getAuthor().getId().equals(userDetails.getId()))
                .<Map<String, Object>>map(n -> map("id", n.getId(), "title", n.getTitle(), "coverUrl", n.getCoverUrl() != null ? n.getCoverUrl() : "",
                        "status", n.getStatus().name(), "chapters", (long) n.getChapters().size(),
                        "views", n.getViewCount() != null ? n.getViewCount() : 0L,
                        "updatedAt", n.getUpdatedAt()))
                .toList());
    }

    @PostMapping("/author/novels")
    @Transactional
    public ResponseEntity<Map<String, Object>> createNovel(@RequestBody CreateNovelRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        if (req.getTitle() == null || req.getTitle().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Title is required"));
        }
        User author = userRepository.findById(userDetails.getId()).orElseThrow();
        Novel novel = Novel.builder()
                .title(req.getTitle())
                .slug(req.getTitle().toLowerCase().replaceAll("[^a-z0-9]+", "-"))
                .coverUrl(req.getCoverUrl())
                .summary(req.getSummary())
                .status(Novel.NovelStatus.PENDING_APPROVAL)
                .author(author)
                .build();
        if (req.getGenreIds() != null) {
            List<Integer> genreIdInts = req.getGenreIds().stream().map(Long::intValue).toList();
            List<Genre> genres = genreRepository.findAllById(genreIdInts);
            novel.setGenres(genres);
        }
        novelRepository.save(novel);
        return ResponseEntity.ok(map("success", true, "novelId", novel.getId()));
    }

    @PutMapping("/author/novels/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateNovel(@PathVariable Long id, @RequestBody CreateNovelRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Novel novel = novelRepository.findById(id).orElseThrow();
        if (novel.getAuthor() == null || !novel.getAuthor().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your novel"));
        if (req.getTitle() != null) novel.setTitle(req.getTitle());
        if (req.getCoverUrl() != null) novel.setCoverUrl(req.getCoverUrl());
        if (req.getSummary() != null) novel.setSummary(req.getSummary());
        if (req.getGenreIds() != null) {
            List<Integer> genreIdInts = req.getGenreIds().stream().map(Long::intValue).toList();
            novel.setGenres(genreRepository.findAllById(genreIdInts));
        }
        novelRepository.save(novel);
        return ResponseEntity.ok(map("success", true));
    }

    @DeleteMapping("/author/novels/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteNovel(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Novel novel = novelRepository.findById(id).orElseThrow();
        if (novel.getAuthor() == null || !novel.getAuthor().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your novel"));
        novelRepository.deleteById(id);
        return ResponseEntity.ok(map("success", true));
    }

    @GetMapping("/author/novels/{id}/chapters")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> authorNovelChapters(@PathVariable Long id) {
        Optional<Novel> opt = novelRepository.findById(id);
        if (opt.isEmpty()) return ResponseEntity.status(404).body(map("error", "Novel not found"));
        List<Map<String, Object>> chapters = opt.get().getChapters().stream()
                .sorted(Comparator.comparingInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()))
                .<Map<String, Object>>map(ch -> map("id", ch.getId(), "number", ch.getChapterNumber(), "title", ch.getTitle(),
                        "status", ch.getStatus().name(), "createdAt", ch.getCreatedAt(), "updatedAt", ch.getUpdatedAt()))
                .toList();
        return ResponseEntity.ok(map("novelId", id, "chapters", chapters));
    }

    @PostMapping("/author/novels/{id}/chapters")
    @Transactional
    public ResponseEntity<Map<String, Object>> createChapter(@PathVariable Long id, @RequestBody CreateChapterRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Novel novel = novelRepository.findById(id).orElseThrow();
        if (novel.getAuthor() == null || !novel.getAuthor().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your novel"));
        int nextNum = novel.getChapters().stream().mapToInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()).max().orElse(0) + 1;
        Chapter ch = Chapter.builder()
                .chapterNumber(req.getChapterNumber() != null ? req.getChapterNumber() : nextNum)
                .title(req.getTitle())
                .content(req.getContent())
                .status(req.isPublish() ? Chapter.ChapterStatus.PUBLISHED : Chapter.ChapterStatus.DRAFT)
                .novel(novel)
                .build();
        chapterRepository.save(ch);
        return ResponseEntity.ok(map("success", true, "chapterId", ch.getId()));
    }

    @PutMapping("/author/chapters/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateChapter(@PathVariable Long id, @RequestBody CreateChapterRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Chapter ch = chapterRepository.findById(id).orElseThrow();
        if (ch.getNovel().getAuthor() == null || !ch.getNovel().getAuthor().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your chapter"));
        if (req.getTitle() != null) ch.setTitle(req.getTitle());
        if (req.getContent() != null) ch.setContent(req.getContent());
        if (req.getChapterNumber() != null) ch.setChapterNumber(req.getChapterNumber());
        if (req.isPublish()) ch.setStatus(Chapter.ChapterStatus.PUBLISHED);
        chapterRepository.save(ch);
        return ResponseEntity.ok(map("success", true));
    }

    @DeleteMapping("/author/chapters/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteChapter(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Chapter ch = chapterRepository.findById(id).orElseThrow();
        if (ch.getNovel().getAuthor() == null || !ch.getNovel().getAuthor().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your chapter"));
        chapterRepository.deleteById(id);
        return ResponseEntity.ok(map("success", true));
    }

    @PostMapping("/author/chapters/{id}/publish")
    @Transactional
    public ResponseEntity<Map<String, Object>> publishChapter(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Chapter ch = chapterRepository.findById(id).orElseThrow();
        if (ch.getNovel().getAuthor() == null || !ch.getNovel().getAuthor().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your chapter"));
        ch.setStatus(Chapter.ChapterStatus.PUBLISHED);
        chapterRepository.save(ch);
        notificationService.notifyChapterPublished(ch.getNovel().getAuthor(), ch.getNovel(), ch);
        notificationService.notifyBookmarkers(ch.getNovel().getAuthor(), ch.getNovel(), ch);
        return ResponseEntity.ok(map("success", true));
    }

    // ==================== TRANSLATOR ====================

    @GetMapping("/translator/dashboard")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> translatorDashboard(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("error", "Login required"));
        List<Novel> novels = novelRepository.findAll().stream()
                .filter(n -> n.getTranslator() != null && n.getTranslator().getId().equals(userDetails.getId())).toList();
        long totalViews = novels.stream().mapToLong(n -> n.getViewCount() == null ? 0L : n.getViewCount()).sum();
        long totalChapters = novels.stream().mapToLong(n -> n.getChapters().size()).sum();
        long totalReviews = commentRepository.findAll().stream()
                .filter(c -> c.getNovel() != null && c.getNovel().getTranslator() != null && c.getNovel().getTranslator().getId().equals(userDetails.getId())).count();
        return ResponseEntity.ok(map(
                "totalViews", totalViews, "totalChapters", totalChapters,
                "totalReviews", totalReviews, "points", totalViews / 5 + totalReviews * 10,
                "novelCount", (long) novels.size()
        ));
    }

    @GetMapping("/translator/novels")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> translatorNovels(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(List.of());
        return ResponseEntity.ok(novelRepository.findAll().stream()
                .filter(n -> n.getTranslator() != null && n.getTranslator().getId().equals(userDetails.getId()))
                .<Map<String, Object>>map(n -> map("id", n.getId(), "title", n.getTitle(), "coverUrl", n.getCoverUrl() != null ? n.getCoverUrl() : "",
                        "status", n.getStatus().name(), "chapters", (long) n.getChapters().size(),
                        "views", n.getViewCount() != null ? n.getViewCount() : 0L,
                        "updatedAt", n.getUpdatedAt()))
                .toList());
    }

    @PostMapping("/translator/novels")
    @Transactional
    public ResponseEntity<Map<String, Object>> createTranslatedNovel(@RequestBody CreateNovelRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        if (req.getTitle() == null || req.getTitle().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "Title is required"));
        }
        User translator = userRepository.findById(userDetails.getId()).orElseThrow();
        Novel novel = Novel.builder()
                .title(req.getTitle())
                .slug(req.getTitle().toLowerCase().replaceAll("[^a-z0-9]+", "-"))
                .coverUrl(req.getCoverUrl())
                .summary(req.getSummary())
                .status(Novel.NovelStatus.PENDING_APPROVAL)
                .author(translator)
                .translator(translator)
                .build();
        if (req.getGenreIds() != null) {
            List<Integer> genreIdInts = req.getGenreIds().stream().map(Long::intValue).toList();
            List<Genre> genres = genreRepository.findAllById(genreIdInts);
            novel.setGenres(genres);
        }
        novelRepository.save(novel);
        return ResponseEntity.ok(map("success", true, "novelId", novel.getId()));
    }

    @PutMapping("/translator/novels/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateTranslatedNovel(@PathVariable Long id, @RequestBody CreateNovelRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Novel novel = novelRepository.findById(id).orElseThrow();
        if (novel.getTranslator() == null || !novel.getTranslator().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your novel"));
        if (req.getTitle() != null) novel.setTitle(req.getTitle());
        if (req.getCoverUrl() != null) novel.setCoverUrl(req.getCoverUrl());
        if (req.getSummary() != null) novel.setSummary(req.getSummary());
        if (req.getGenreIds() != null) {
            List<Integer> genreIdInts = req.getGenreIds().stream().map(Long::intValue).toList();
            novel.setGenres(genreRepository.findAllById(genreIdInts));
        }
        novelRepository.save(novel);
        return ResponseEntity.ok(map("success", true));
    }

    @DeleteMapping("/translator/novels/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteTranslatedNovel(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Novel novel = novelRepository.findById(id).orElseThrow();
        if (novel.getTranslator() == null || !novel.getTranslator().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your novel"));
        novelRepository.deleteById(id);
        return ResponseEntity.ok(map("success", true));
    }

    @GetMapping("/translator/novels/{id}/chapters")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> translatorNovelChapters(@PathVariable Long id) {
        Optional<Novel> opt = novelRepository.findById(id);
        if (opt.isEmpty()) return ResponseEntity.status(404).body(map("error", "Novel not found"));
        List<Map<String, Object>> chapters = opt.get().getChapters().stream()
                .sorted(Comparator.comparingInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()))
                .<Map<String, Object>>map(ch -> map("id", ch.getId(), "number", ch.getChapterNumber(), "title", ch.getTitle(),
                        "status", ch.getStatus().name(), "createdAt", ch.getCreatedAt(), "updatedAt", ch.getUpdatedAt()))
                .toList();
        return ResponseEntity.ok(map("novelId", id, "chapters", chapters));
    }

    @PostMapping("/translator/novels/{id}/chapters")
    @Transactional
    public ResponseEntity<Map<String, Object>> createTranslatedChapter(@PathVariable Long id, @RequestBody CreateChapterRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Novel novel = novelRepository.findById(id).orElseThrow();
        if (novel.getTranslator() == null || !novel.getTranslator().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your novel"));
        int nextNum = novel.getChapters().stream().mapToInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()).max().orElse(0) + 1;
        Chapter ch = Chapter.builder()
                .chapterNumber(req.getChapterNumber() != null ? req.getChapterNumber() : nextNum)
                .title(req.getTitle())
                .content(req.getContent())
                .status(req.isPublish() ? Chapter.ChapterStatus.PUBLISHED : Chapter.ChapterStatus.DRAFT)
                .novel(novel)
                .build();
        chapterRepository.save(ch);
        return ResponseEntity.ok(map("success", true, "chapterId", ch.getId()));
    }

    @PutMapping("/translator/chapters/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateTranslatedChapter(@PathVariable Long id, @RequestBody CreateChapterRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Chapter ch = chapterRepository.findById(id).orElseThrow();
        if (ch.getNovel().getTranslator() == null || !ch.getNovel().getTranslator().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your chapter"));
        if (req.getTitle() != null) ch.setTitle(req.getTitle());
        if (req.getContent() != null) ch.setContent(req.getContent());
        if (req.getChapterNumber() != null) ch.setChapterNumber(req.getChapterNumber());
        if (req.isPublish()) ch.setStatus(Chapter.ChapterStatus.PUBLISHED);
        chapterRepository.save(ch);
        return ResponseEntity.ok(map("success", true));
    }

    @DeleteMapping("/translator/chapters/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteTranslatedChapter(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Chapter ch = chapterRepository.findById(id).orElseThrow();
        if (ch.getNovel().getTranslator() == null || !ch.getNovel().getTranslator().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your chapter"));
        chapterRepository.deleteById(id);
        return ResponseEntity.ok(map("success", true));
    }

    @PostMapping("/translator/chapters/{id}/publish")
    @Transactional
    public ResponseEntity<Map<String, Object>> publishTranslatedChapter(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        Chapter ch = chapterRepository.findById(id).orElseThrow();
        if (ch.getNovel().getTranslator() == null || !ch.getNovel().getTranslator().getId().equals(userDetails.getId()))
            return ResponseEntity.status(403).body(map("success", false, "message", "Not your chapter"));
        ch.setStatus(Chapter.ChapterStatus.PUBLISHED);
        chapterRepository.save(ch);
        notificationService.notifyChapterPublished(ch.getNovel().getAuthor(), ch.getNovel(), ch);
        notificationService.notifyBookmarkers(ch.getNovel().getAuthor(), ch.getNovel(), ch);
        return ResponseEntity.ok(map("success", true));
    }

    // ==================== GENRES (public) ====================

    @GetMapping("/genres")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> getGenres() {
        return ResponseEntity.ok(genreRepository.findAll().stream()
                .<Map<String, Object>>map(g -> map("id", g.getId(), "name", g.getName(), "slug", g.getSlug(), "description", g.getDescription() != null ? g.getDescription() : ""))
                .toList());
    }

    // ==================== ABUSE REPORTS ====================

    @PostMapping("/reports")
    @Transactional
    public ResponseEntity<Map<String, Object>> createReport(@RequestBody CreateReportRequest req, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("success", false));
        if (req.getTargetType() == null || req.getReason() == null) {
            return ResponseEntity.badRequest().body(map("success", false, "message", "targetType and reason are required"));
        }
        User reporter = userRepository.findById(userDetails.getId()).orElseThrow();
        AbuseReport report = AbuseReport.builder()
                .targetType(AbuseReport.ReportTargetType.valueOf(req.getTargetType().toUpperCase()))
                .targetId(req.getTargetId())
                .reasonCategory(AbuseReport.ReportReason.valueOf(req.getReason().toUpperCase()))
                .description(req.getDescription())
                .status(AbuseReport.ReportStatus.PENDING)
                .reporter(reporter)
                .build();
        abuseReportRepository.save(report);
        return ResponseEntity.ok(map("success", true, "reportId", report.getId()));
    }

    @GetMapping("/reports/my")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> myReports(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("error", "Login required"));
        List<Map<String, Object>> reports = abuseReportRepository.findAll().stream()
                .filter(r -> r.getReporter() != null && r.getReporter().getId().equals(userDetails.getId()))
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .<Map<String, Object>>map(r -> map("id", r.getId(), "targetType", r.getTargetType().name(), "targetId", r.getTargetId(),
                        "reason", r.getReasonCategory().name(), "description", r.getDescription() != null ? r.getDescription() : "",
                        "status", r.getStatus().name(), "createdAt", r.getCreatedAt()))
                .toList();
        return ResponseEntity.ok(map("reports", reports, "count", reports.size()));
    }

    // ==================== HELPER METHODS ====================

    private ResponseEntity<Map<String, Object>> requireRole(CustomUserDetails userDetails, User.UserRole role) {
        if (userDetails == null) return ResponseEntity.status(401).body(map("error", "Login required"));
        User user = userRepository.findById(userDetails.getId()).orElse(null);
        if (user == null || user.getRole() != role) return ResponseEntity.status(403).body(map("error", "Access denied"));
        return null;
    }

    private Map<String, Object> toNovelSummary(Novel n) {
        int latest = n.getChapters() == null ? 0 : n.getChapters().stream()
                .filter(ch -> ch.getStatus() == Chapter.ChapterStatus.PUBLISHED)
                .mapToInt(ch -> ch.getChapterNumber() == null ? 0 : ch.getChapterNumber()).max().orElse(0);
        return map("id", n.getId(), "title", n.getTitle(), "coverUrl", n.getCoverUrl() != null ? n.getCoverUrl() : "",
                "author", n.getAuthor() != null ? n.getAuthor().getUsername() : "Unknown",
                "status", n.getStatus().name(), "viewCount", n.getViewCount() != null ? n.getViewCount() : 0L,
                "latestChapter", latest, "genres", n.getGenres().stream().map(Genre::getName).toList(),
                "updatedAt", n.getUpdatedAt());
    }

    private Map<String, Object> toRankItem(Novel n) {
        return map("id", n.getId(), "title", n.getTitle(),
                "author", n.getAuthor() != null ? n.getAuthor().getUsername() : "Unknown",
                "viewCount", n.getViewCount() != null ? n.getViewCount() : 0L);
    }

    private Map<String, Object> toCommentMap(Comment comment, List<Comment> allComments, Long userId) {
        String username = comment.getUser() != null ? comment.getUser().getUsername() : "User";
        long likeCount = commentLikeRepository.countByCommentId(comment.getId());
        boolean liked = userId != null && commentLikeRepository.existsByUserIdAndCommentId(userId, comment.getId());
        List<Map<String, Object>> replies = allComments.stream()
                .filter(r -> r.getParent() != null && r.getParent().getId().equals(comment.getId()))
                .<Map<String, Object>>map(r -> {
                    String replyUser = r.getUser() != null ? r.getUser().getUsername() : "User";
                    long replyLikes = commentLikeRepository.countByCommentId(r.getId());
                    boolean replyLiked = userId != null && commentLikeRepository.existsByUserIdAndCommentId(userId, r.getId());
                    return map("id", r.getId(), "user", replyUser, "content", r.getContent(),
                            "createdAt", r.getCreatedAt(), "parentAuthor", username,
                            "likes", replyLikes, "liked", replyLiked);
                }).toList();
        return map("id", comment.getId(), "user", username, "content", comment.getContent(),
                "rating", comment.getRatingStars() != null ? comment.getRatingStars() : null,
                "createdAt", comment.getCreatedAt(), "likes", likeCount, "liked", liked, "replies", replies);
    }

    // ==================== REQUEST DTOs ====================

    @Data
    public static class RegisterRequest {
        private String username;
        private String email;
        private String password;
        private String confirmPassword;
    }

    @Data
    public static class CommentRequest {
        private String content;
        private Integer rating;
    }

    @Data
    public static class ReplyRequest {
        private Long parentId;
        private String content;
    }

    @Data
    public static class ChangePasswordRequest {
        private String oldPassword;
        private String newPassword;
    }

    @Data
    public static class CreateNovelRequest {
        private String title;
        private String coverUrl;
        private String summary;
        private List<Long> genreIds;
    }

    @Data
    public static class CreateChapterRequest {
        private Integer chapterNumber;
        private String title;
        private String content;
        private boolean publish;
    }

    @Data
    public static class CreateReportRequest {
        private String targetType;
        private Long targetId;
        private String reason;
        private String description;
    }

    @Data
    public static class LoginRequest {
        private String username;
        private String password;
    }
}
