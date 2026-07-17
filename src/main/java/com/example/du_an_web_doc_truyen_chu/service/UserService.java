package com.example.du_an_web_doc_truyen_chu.service;

import com.example.du_an_web_doc_truyen_chu.dto.UserRegisterDTO;
import com.example.du_an_web_doc_truyen_chu.dto.UserProfileDTO;

public interface UserService {
    void registerNewUser(UserRegisterDTO dto);

    void updateProfile(Long userId, UserProfileDTO dto);

    void updateAvatarUrl(Long userId, String avatarUrl);
}
