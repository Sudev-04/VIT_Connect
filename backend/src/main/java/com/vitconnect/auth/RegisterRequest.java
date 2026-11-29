package com.vitconnect.auth;

import com.vitconnect.user.Campus;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72, message = "must be 8 to 72 characters") String password,
        @NotBlank @Size(max = 100) String fullName,
        @NotNull Campus campus,
        @Size(max = 100) String branch,
        @Min(2000) @Max(2100) Integer graduationYear) {
}
