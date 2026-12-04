package com.example.UserService.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserRequest {

    @NotBlank(message = "User name is required")
    @Size(max = 120, message = "User name must not exceed 120 characters")
    private String name;

    @NotBlank(message = "User email is required")
    @Email(message = "User email format is invalid")
    @Size(max = 150, message = "User email must not exceed 150 characters")
    private String email;

    @NotBlank(message = "User password is required")
    @Size(min = 8, max = 100, message = "User password must be between 8 and 100 characters")
    private String password;

    @Size(max = 40, message = "User role must not exceed 40 characters")
    private String role;
}
