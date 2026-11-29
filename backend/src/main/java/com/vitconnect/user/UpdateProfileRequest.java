package com.vitconnect.user;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of PUT /api/users/me. The whole profile is sent each time (replace, not patch). */
public record UpdateProfileRequest(
        @NotBlank @Size(max = 100) String fullName,
        @Size(max = 100) String branch,
        @Min(2000) @Max(2100) Integer graduationYear,
        @Size(max = 500) String bio,
        @Size(max = 255) @Pattern(regexp = "^$|^https?://.+", message = "must be a link starting with http(s)://")
        String githubUrl,
        @Size(max = 255) @Pattern(regexp = "^$|^https?://.+", message = "must be a link starting with http(s)://")
        String linkedinUrl,
        @Size(max = 20, message = "at most 20 skills") List<@NotBlank @Size(max = 50) String> skills) {
}
