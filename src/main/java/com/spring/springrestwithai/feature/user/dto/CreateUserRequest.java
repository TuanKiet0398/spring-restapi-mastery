package com.spring.springrestwithai.feature.user.dto;

import jakarta.validation.constraints.*;
import com.spring.springrestwithai.feature.user.User.GenderEnum;

import java.util.List;

public record CreateUserRequest(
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

        @Size(max = 255, message = "Địa chỉ không được quá 255 ký tự")
        String address,

        GenderEnum gender,

        @Size(max = 255, message = "Tên file avatar không được quá 255 ký tự")
        @Pattern(regexp = "[A-Za-z0-9._-]{1,255}", message = "avatar phải là tên file đã upload")
        String avatar,

        Long companyId,

        @NotNull(message = "roleIds không được null") List<@NotNull Long> roleIds) {
}
