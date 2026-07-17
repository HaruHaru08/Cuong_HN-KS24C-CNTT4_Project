package com.example.du_an_web_doc_truyen_chu.service;

import com.example.du_an_web_doc_truyen_chu.dto.UserRegisterDTO;
import com.example.du_an_web_doc_truyen_chu.dto.UserProfileDTO;
import com.example.du_an_web_doc_truyen_chu.entity.User;
import com.example.du_an_web_doc_truyen_chu.exception.EmailAlreadyExistsException;
import com.example.du_an_web_doc_truyen_chu.exception.UsernameAlreadyExistsException;
import com.example.du_an_web_doc_truyen_chu.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void registerNewUser(UserRegisterDTO dto) {
        log.info("Attempting to register new user: {}", dto.getUsername());

        if (userRepository.findByUsername(dto.getUsername()).isPresent()) {
            log.warn("Registration failed - username already exists: {}", dto.getUsername());
            throw new UsernameAlreadyExistsException(
                    "Tên đăng nhập này đã được sử dụng. Vui lòng chọn tên khác.");
        }

        if (userRepository.findByEmail(dto.getEmail()).isPresent()) {
            log.warn("Registration failed - email already exists: {}", dto.getEmail());
            throw new EmailAlreadyExistsException(
                    "Email này đã được sử dụng. Vui lòng sử dụng email khác.");
        }

        try {
            User user = User.builder()
                    .username(dto.getUsername().trim())
                    .email(dto.getEmail().trim().toLowerCase())
                    .password(passwordEncoder.encode(dto.getPassword()))
                    .role(User.UserRole.READER)
                    .status(User.UserStatus.ACTIVE)
                    .build();

            userRepository.save(user);
            log.info("User registered successfully: {}", user.getUsername());
        } catch (DataIntegrityViolationException e) {
            log.error("Database constraint violation during registration for user: {}",
                    dto.getUsername(), e);
            throw new UsernameAlreadyExistsException(
                    "Tên đăng nhập hoặc email đã tồn tại trong hệ thống.");
        }
    }

    @Override
    @Transactional
    public void updateProfile(Long userId, UserProfileDTO dto) {
        log.info("Attempting to update profile for user ID: {}", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> {
                    log.warn("User not found with ID: {}", userId);
                    return new IllegalArgumentException("Người dùng không được tìm thấy.");
                });

        if (dto.getFullName() != null && !dto.getFullName().isBlank()) {
            user.setFullName(dto.getFullName().trim());
        }

        if (dto.getEmail() != null && !dto.getEmail().isBlank()) {
            String newEmail = dto.getEmail().trim().toLowerCase();
            if (!newEmail.equals(user.getEmail())) {
                if (userRepository.findByEmail(newEmail).isPresent()) {
                    throw new IllegalArgumentException("Email này đã được sử dụng bởi tài khoản khác.");
                }
                user.setEmail(newEmail);
            }
        }

        if (dto.getPhoneNumber() != null && !dto.getPhoneNumber().isBlank()) {
            user.setPhoneNumber(dto.getPhoneNumber().trim());
        }

        if (dto.getDateOfBirth() != null) {
            user.setDateOfBirth(dto.getDateOfBirth());
        }

        if (dto.getGender() != null && !dto.getGender().isBlank()) {
            user.setGender(dto.getGender().trim());
        }

        if (dto.getBio() != null && !dto.getBio().isBlank()) {
            user.setBio(dto.getBio().trim());
        }

        try {
            userRepository.save(user);
            log.info("Profile updated successfully for user ID: {}", userId);
        } catch (DataIntegrityViolationException e) {
            log.error("Database constraint violation during profile update for user ID: {}", userId, e);
            throw new RuntimeException("Cập nhật hồ sơ thất bại do lỗi cơ sở dữ liệu.");
        }
    }

    @Override
    @Transactional
    public void updateAvatarUrl(Long userId, String avatarUrl) {
        log.info("Updating avatar URL for user ID: {}", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> {
                    log.warn("User not found with ID: {}", userId);
                    return new IllegalArgumentException("Người dùng không được tìm thấy.");
                });

        user.setAvatarUrl(avatarUrl);

        try {
            userRepository.save(user);
            log.info("Avatar URL updated successfully for user ID: {}", userId);
        } catch (DataIntegrityViolationException e) {
            log.error("Database constraint violation during avatar update for user ID: {}", userId, e);
            throw new RuntimeException("Cập nhật hình ảnh đại diện thất bại do lỗi cơ sở dữ liệu.");
        }
    }
}
