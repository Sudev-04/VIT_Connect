package com.vitconnect.user;

import java.time.Instant;
import java.util.List;

/** What the API returns for a profile. Never includes the password hash. */
public record UserProfileResponse(
        Long id,
        String email,
        String fullName,
        Campus campus,
        String branch,
        Integer graduationYear,
        String bio,
        String githubUrl,
        String linkedinUrl,
        List<String> skills,
        Role role,
        Instant createdAt) {

    public static UserProfileResponse from(User u) {
        return new UserProfileResponse(u.getId(), u.getEmail(), u.getFullName(), u.getCampus(), u.getBranch(),
                u.getGraduationYear(), u.getBio(), u.getGithubUrl(), u.getLinkedinUrl(),
                u.getSkills().stream().map(Skill::getName).sorted().toList(),
                u.getRole(),
                u.getCreatedAt());
    }
}
