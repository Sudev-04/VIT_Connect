package com.vitconnect.post;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/posts. For TEAM_REQUEST, title and teamSizeNeeded are required too
 * (checked in PostService, because the rule depends on the type).
 */
public record CreatePostRequest(
        @NotNull PostType type,
        @NotBlank @Size(max = 2000) String content,
        @Size(max = 120) String title,
        @Size(max = 120) String eventName,
        @Min(1) @Max(20) Integer teamSizeNeeded,
        @Size(max = 10, message = "at most 10 skills") List<@NotBlank @Size(max = 50) String> skills) {
}
