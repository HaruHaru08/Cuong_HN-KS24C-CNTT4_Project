package com.example.du_an_web_doc_truyen_chu.security;

import com.example.du_an_web_doc_truyen_chu.entity.User;
import com.example.du_an_web_doc_truyen_chu.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class CustomAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private final UserRepository userRepository;

    @Override
    @Transactional
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication)
            throws IOException, ServletException {

        String username = authentication.getName();
        userRepository.findByUsernameOrEmail(username).ifPresent(user -> {
            if (user.getFailedLoginAttempts() > 0 || user.getLockedUntil() != null) {
                log.info("Login success: resetting failed login attempts for [{}]", username);
                user.setFailedLoginAttempts(0);
                user.setLockedUntil(null);
                userRepository.save(user);
            }
        });

        var userOpt = userRepository.findByUsernameOrEmail(username);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (user.getRole() == User.UserRole.ADMIN) {
                response.sendRedirect("/admin/dashboard");
                return;
            } else if (user.getRole() == User.UserRole.CREATOR) {
                response.sendRedirect("/author/dashboard");
                return;
            } else if (user.getRole() == User.UserRole.TRANSLATOR) {
                response.sendRedirect("/translator/dashboard");
                return;
            }
        }

        response.sendRedirect("/home");
    }
}
