package com.example.du_an_web_doc_truyen_chu.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileDTO {

    @NotBlank(message = "Tên hiển thị không được để trống")
    @Size(max = 50, message = "Tên hiển thị không vượt quá 50 ký tự")
    private String fullName;

    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không hợp lệ")
    @Size(max = 100, message = "Email không vượt quá 100 ký tự")
    private String email;

    @Pattern(
            regexp = "^(0)[0-9]{9}$",
            message = "Số điện thoại phải là số Việt Nam hợp lệ (10 chữ số, bắt đầu bằng 0)"
    )
    private String phoneNumber;

    @PastOrPresent(message = "Ngày sinh không được là ngày trong tương lai")
    private LocalDate dateOfBirth;

    private String gender;

    @Size(max = 500, message = "Tiểu sử không vượt quá 500 ký tự")
    private String bio;
}
