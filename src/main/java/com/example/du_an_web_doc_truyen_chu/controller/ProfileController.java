package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.dto.UserProfileDTO;
import com.example.du_an_web_doc_truyen_chu.entity.Bookmark;
import com.example.du_an_web_doc_truyen_chu.entity.ReadingHistory;
import com.example.du_an_web_doc_truyen_chu.entity.User;
import com.example.du_an_web_doc_truyen_chu.repository.BookmarkRepository;
import com.example.du_an_web_doc_truyen_chu.repository.ReadingHistoryRepository;
import com.example.du_an_web_doc_truyen_chu.repository.UserRepository;
import com.example.du_an_web_doc_truyen_chu.security.CustomUserDetails;
import com.example.du_an_web_doc_truyen_chu.service.UserService;
import com.example.du_an_web_doc_truyen_chu.service.FileStorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/profile")
@RequiredArgsConstructor
@Slf4j
public class ProfileController {

    private final UserService userService;
    private final FileStorageService fileStorageService;
    private final UserRepository userRepository;
    private final BookmarkRepository bookmarkRepository;
    private final ReadingHistoryRepository readingHistoryRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping
    @Transactional(readOnly = true)
    public String profile(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        if (userDetails == null) {
            return "redirect:/login";
        }
        User user = userRepository.findById(userDetails.getId()).orElseThrow();

        model.addAttribute("username", user.getUsername());
        model.addAttribute("email", user.getEmail());
        model.addAttribute("fullName", user.getFullName());
        model.addAttribute("gender", user.getGender() == null ? "other" : user.getGender());
        model.addAttribute("dob", user.getDateOfBirth() == null ? LocalDate.now() : user.getDateOfBirth());
        model.addAttribute("bio", user.getBio() == null ? "" : user.getBio());
        model.addAttribute("avatarUrl", user.getAvatarUrl());

        List<ReadingHistory> histories = readingHistoryRepository.findByUserIdOrderByUpdatedAtDesc(user.getId());
        Map<Long, ReadingHistory> latestByNovel = histories.stream().collect(java.util.stream.Collectors.toMap(
                h -> h.getNovel().getId(), h -> h, (a, b) -> a.getUpdatedAt().isAfter(b.getUpdatedAt()) ? a : b
        ));

        List<Map<String, Object>> bookmarks = bookmarkRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(b -> toBookmarkModel(b, latestByNovel.get(b.getNovel().getId())))
                .toList();
        model.addAttribute("bookmarks", bookmarks);

        List<Map<String, Object>> history = histories.stream()
                .limit(20)
                .map(this::toHistoryModel)
                .toList();
        model.addAttribute("history", history);

        return "profile";
    }

    private Map<String, Object> toBookmarkModel(Bookmark bookmark, ReadingHistory latestHistory) {
        int chapterNum = latestHistory != null && latestHistory.getChapter() != null ? latestHistory.getChapter().getChapterNumber() : 0;
        String lastRead = chapterNum > 0 ? "Ch. " + chapterNum : "Ch. N/A";
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("id", bookmark.getNovel().getId());
        map.put("coverUrl", bookmark.getNovel().getCoverUrl() != null ? bookmark.getNovel().getCoverUrl() : "");
        map.put("title", bookmark.getNovel().getTitle());
        map.put("author", bookmark.getNovel().getAuthor() != null ? bookmark.getNovel().getAuthor().getUsername() : "Unknown");
        map.put("chapters", bookmark.getNovel().getChapters().size());
        map.put("lastRead", lastRead);
        map.put("saved", relativeTime(bookmark.getCreatedAt()));
        return map;
    }

    private Map<String, Object> toHistoryModel(ReadingHistory h) {
        int chapterNum = h.getChapter() != null && h.getChapter().getChapterNumber() != null ? h.getChapter().getChapterNumber() : 0;
        int progress = h.getProgressPercentage() == null ? 0 : (int) Math.round(h.getProgressPercentage());
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("id", h.getId());
        map.put("novelId", h.getNovel().getId());
        map.put("chapterId", h.getChapter() != null ? h.getChapter().getId() : 0L);
        map.put("coverUrl", h.getNovel().getCoverUrl() != null ? h.getNovel().getCoverUrl() : "");
        map.put("title", h.getNovel().getTitle());
        map.put("chapter", chapterNum > 0 ? "Ch. " + chapterNum : "Ch. N/A");
        map.put("date", relativeTime(h.getUpdatedAt()));
        map.put("progress", progress + "%");
        return map;
    }

    private String relativeTime(java.time.LocalDateTime time) {
        var now = java.time.LocalDateTime.now();
        var d = java.time.Duration.between(time, now);
        if (d.toDays() > 0) return d.toDays() + " days ago";
        if (d.toHours() > 0) return d.toHours() + " hours ago";
        if (d.toMinutes() > 0) return d.toMinutes() + " minutes ago";
        return "just now";
    }

    @PostMapping("/update")
    public String updateProfile(
            @Valid @ModelAttribute("profileForm") UserProfileDTO profileDTO,
            BindingResult bindingResult,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Model model,
            RedirectAttributes redirectAttributes) {

        log.info("Profile update request received for user: {}", 
                userDetails != null ? userDetails.getId() : "ANONYMOUS");

        if (userDetails == null) {
            log.warn("Unauthorized profile update attempt - user not authenticated");
            redirectAttributes.addFlashAttribute("error", "Bạn phải đăng nhập để cập nhật hồ sơ.");
            return "redirect:/login";
        }

        if (bindingResult.hasErrors()) {
            log.warn("Validation errors in profile update: {}", bindingResult.getErrorCount());
            bindingResult.getAllErrors().forEach(error ->
                    log.debug("Validation error: {}", error.getDefaultMessage())
            );
            model.addAttribute("errors", bindingResult.getAllErrors());
            return "profile";
        }

        try {
            userService.updateProfile(userDetails.getId(), profileDTO);
            log.info("Profile updated successfully for user ID: {}", userDetails.getId());
            redirectAttributes.addFlashAttribute("success", "Cập nhật thông tin thành công!");
            return "redirect:/profile";
        } catch (IllegalArgumentException e) {
            log.error("User not found during profile update: {}", userDetails.getId(), e);
            redirectAttributes.addFlashAttribute("error", "Người dùng không được tìm thấy.");
            return "redirect:/profile";
        } catch (Exception e) {
            log.error("Error updating profile for user ID: {}", userDetails.getId(), e);
            redirectAttributes.addFlashAttribute("error", "Có lỗi xảy ra khi cập nhật hồ sơ. Vui lòng thử lại.");
            return "redirect:/profile";
        }
    }

    @PostMapping("/avatar")
    public String uploadAvatar(
            @RequestParam("avatarFile") MultipartFile avatarFile,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            RedirectAttributes redirectAttributes) {

        log.info("Avatar upload request received for user: {}", 
                userDetails != null ? userDetails.getId() : "ANONYMOUS");

        if (userDetails == null) {
            log.warn("Unauthorized avatar upload attempt - user not authenticated");
            redirectAttributes.addFlashAttribute("error", "Bạn phải đăng nhập để tải lên hình ảnh.");
            return "redirect:/login";
        }

        try {
            String avatarPath = fileStorageService.storeFile(avatarFile);
            log.info("Avatar uploaded successfully: {} for user ID: {}", avatarPath, userDetails.getId());

            userService.updateAvatarUrl(userDetails.getId(), avatarPath);
            log.info("Avatar URL updated in database for user ID: {}", userDetails.getId());

            redirectAttributes.addFlashAttribute("success", "Cập nhật hình ảnh đại diện thành công!");
            return "redirect:/profile";

        } catch (IllegalArgumentException e) {
            log.warn("Validation error during avatar upload: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/profile";

        } catch (IOException e) {
            log.error("IO error during avatar upload for user ID: {}", userDetails.getId(), e);
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/profile";

        } catch (Exception e) {
            log.error("Unexpected error during avatar upload for user ID: {}", userDetails.getId(), e);
            redirectAttributes.addFlashAttribute("error", 
                    "Có lỗi xảy ra khi tải lên hình ảnh. Vui lòng thử lại.");
            return "redirect:/profile";
        }
    }

    @GetMapping("/change-password")
    @Transactional(readOnly = true)
    public String changePasswordPage(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        if (userDetails == null) return "redirect:/login";
        model.addAttribute("username", userRepository.findById(userDetails.getId()).map(User::getUsername).orElse(""));
        return "profile";
    }

    @PostMapping("/change-password")
    public String changePassword(
            @RequestParam String currentPassword,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            RedirectAttributes redirectAttributes) {

        if (userDetails == null) {
            redirectAttributes.addFlashAttribute("error", "Bạn phải đăng nhập để đổi mật khẩu.");
            return "redirect:/login";
        }

        User user = userRepository.findById(userDetails.getId()).orElse(null);
        if (user == null) {
            redirectAttributes.addFlashAttribute("error", "Người dùng không tìm thấy.");
            return "redirect:/login";
        }

        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            redirectAttributes.addFlashAttribute("error", "Mật khẩu hiện tại không đúng.");
            return "redirect:/profile";
        }

        if (newPassword == null || newPassword.length() < 6) {
            redirectAttributes.addFlashAttribute("error", "Mật khẩu mới phải có ít nhất 6 ký tự.");
            return "redirect:/profile";
        }

        if (!newPassword.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute("error", "Mật khẩu xác nhận không khớp.");
            return "redirect:/profile";
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        redirectAttributes.addFlashAttribute("success", "Đổi mật khẩu thành công!");
        return "redirect:/profile";
    }
}
