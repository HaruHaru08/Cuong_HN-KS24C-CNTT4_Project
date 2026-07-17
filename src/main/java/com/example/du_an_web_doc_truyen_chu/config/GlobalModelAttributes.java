package com.example.du_an_web_doc_truyen_chu.config;

import com.example.du_an_web_doc_truyen_chu.security.CustomUserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAttributes {

    @ModelAttribute
    public void addUserInfo(@AuthenticationPrincipal CustomUserDetails userDetails,
                            org.springframework.ui.Model model) {
        if (userDetails != null) {
            model.addAttribute("currentUserName", userDetails.getUsername());
            model.addAttribute("currentDisplayName", userDetails.getFullName() != null
                    ? userDetails.getFullName() : userDetails.getUsername());
            model.addAttribute("currentUserAvatar", userDetails.getAvatarUrl());
        } else {
            model.addAttribute("currentUserName", null);
            model.addAttribute("currentDisplayName", null);
            model.addAttribute("currentUserAvatar", null);
        }
    }
}
