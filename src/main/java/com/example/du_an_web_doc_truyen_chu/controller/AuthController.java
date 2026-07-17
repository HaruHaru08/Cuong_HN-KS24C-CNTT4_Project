package com.example.du_an_web_doc_truyen_chu.controller;

import com.example.du_an_web_doc_truyen_chu.dto.UserRegisterDTO;
import com.example.du_an_web_doc_truyen_chu.exception.EmailAlreadyExistsException;
import com.example.du_an_web_doc_truyen_chu.exception.UsernameAlreadyExistsException;
import com.example.du_an_web_doc_truyen_chu.service.UserService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final UserService userService;

    @GetMapping("/login")
    public String login(
            @RequestParam(value = "error", required = false) String error,
            @RequestParam(value = "logout", required = false) String logout,
            @RequestParam(value = "expired", required = false) String expired,
            HttpSession session,
            Model model
    ) {
        if (error != null) {
            String sessionError = (String) session.getAttribute("loginError");
            if (sessionError != null) {
                model.addAttribute("loginError", sessionError);
                session.removeAttribute("loginError");
            } else {
                model.addAttribute("loginError", "Tên đăng nhập hoặc mật khẩu không chính xác");
            }
        }

        if (logout != null) {
            model.addAttribute("logoutMessage", "Bạn đã đăng xuất thành công");
        }

        if (expired != null) {
            model.addAttribute("loginError", "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
        }

        return "login";
    }

    @GetMapping("/register")
    public String register(Model model) {
        if (!model.containsAttribute("userRegisterDTO")) {
            model.addAttribute("userRegisterDTO", new UserRegisterDTO());
        }
        return "register";
    }

    @PostMapping("/register")
    public String registerAccount(
            @Valid @ModelAttribute("userRegisterDTO") UserRegisterDTO dto,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            log.warn("Registration validation failed for user: {}", dto.getUsername());
            return "register";
        }

        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            log.warn("Password mismatch for user: {}", dto.getUsername());
            bindingResult.rejectValue("confirmPassword", "error.confirmPassword",
                    "Xác nhận mật khẩu không khớp");
            return "register";
        }

        try {
            userService.registerNewUser(dto);
            log.info("User registered successfully: {}", dto.getUsername());
            redirectAttributes.addFlashAttribute("registerSuccess",
                    "Đăng ký thành công! Vui lòng đăng nhập.");
            return "redirect:/login";
        } catch (UsernameAlreadyExistsException e) {
            log.warn("Username already exists: {}", dto.getUsername());
            bindingResult.rejectValue("username", "error.username", e.getMessage());
            return "register";
        } catch (EmailAlreadyExistsException e) {
            log.warn("Email already exists: {}", dto.getEmail());
            bindingResult.rejectValue("email", "error.email", e.getMessage());
            return "register";
        } catch (Exception e) {
            log.error("Unexpected error during registration for user: {}", dto.getUsername(), e);
            model.addAttribute("globalError", "Đã xảy ra lỗi hệ thống. Vui lòng thử lại sau.");
            return "register";
        }
    }
}
