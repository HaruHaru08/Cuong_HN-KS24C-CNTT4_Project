package com.example.du_an_web_doc_truyen_chu.security;

import com.example.du_an_web_doc_truyen_chu.entity.User;
import com.example.du_an_web_doc_truyen_chu.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class CustomAuthenticationFailureHandler implements AuthenticationFailureHandler {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_DURATION_MINUTES = 15;

    private final UserRepository userRepository;

    @Override
    public void onAuthenticationFailure(HttpServletRequest request,
                                        HttpServletResponse response,
                                        AuthenticationException exception)
            throws IOException, ServletException {

        String login = request.getParameter("username");
        String message;

        if (exception instanceof LockedException) {
            message = "Tài khoản của bạn đã bị tạm khóa do đăng nhập sai nhiều lần. Vui lòng thử lại sau 15 phút.";
            log.warn("Login failed: account [{}] is locked until {}", login,
                    userRepository.findByUsernameOrEmail(login)
                            .map(u -> u.getLockedUntil().toString())
                            .orElse("unknown"));
        } else if (exception instanceof DisabledException) {
            message = "Tài khoản của bạn đã bị vô hiệu hóa. Vui lòng liên hệ quản trị viên để được hỗ trợ.";
            log.warn("Login failed: account [{}] is disabled (SUSPENDED)", login);
        } else if (exception instanceof BadCredentialsException) {
            handleBadCredentials(login);
            message = "Tên đăng nhập hoặc mật khẩu không chính xác";
        } else {
            message = "Đăng nhập thất bại. Vui lòng thử lại.";
            log.error("Login failed: unexpected exception for [{}]: {}", login, exception.getMessage());
        }

        HttpSession session = request.getSession();
        session.setAttribute("loginError", message);

        response.sendRedirect("/login?error=true");
    }

    private void handleBadCredentials(String login) {
        if (login == null || login.isBlank()) return;

        Optional<User> userOpt = userRepository.findByUsernameOrEmail(login);
        if (userOpt.isEmpty()) {
            log.warn("BadCredentials for non-existent identifier [{}] – no attempt tracking", login);
            return;
        }

        User user = userOpt.get();
        int attempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(attempts);
        log.warn("Login failed: bad credentials for [{}] – attempt {}/{}",
                login, attempts, MAX_FAILED_ATTEMPTS);

        if (attempts >= MAX_FAILED_ATTEMPTS) {
            user.setLockedUntil(LocalDateTime.now().plusMinutes(LOCK_DURATION_MINUTES));
            log.warn("Account [{}] locked for {} minutes due to {} consecutive failed attempts",
                    login, LOCK_DURATION_MINUTES, MAX_FAILED_ATTEMPTS);
        }

        userRepository.save(user);
    }
}
