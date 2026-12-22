package com.spring.springrestwithai.feature.auth.dto;

import jakarta.validation.constraints.*;
import com.spring.springrestwithai.feature.user.User.GenderEnum;

public record RegisterRequest(
        @NotBlank(message = "Tên không được để trống")
        @Size(min = 2, max = 100, message = "Tên phải từ 2 đến 100 ký tự")
        String name,

        @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không đúng định dạng")
        @Size(max = 255)
        String email,

        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(min = 8, max = 100, message = "Mật khẩu phải từ 8 đến 100 ký tự")
        String password,

        @Min(value = 1, message = "Tuổi phải lớn hơn 0")
        @Max(value = 150, message = "Tuổi không hợp lệ")
        Integer age,

        GenderEnum gender,

        @Size(max = 255, message = "Địa chỉ không được quá 255 ký tự")
        String address) {
}
