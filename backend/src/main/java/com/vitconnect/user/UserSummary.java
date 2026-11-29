package com.vitconnect.user;

import java.util.List;

/** A short card for lists and search results. */
public record UserSummary(Long id, String fullName, Campus campus, String branch, Integer graduationYear,
        List<String> skills) {

    public static UserSummary from(User u) {
        return new UserSummary(u.getId(), u.getFullName(), u.getCampus(), u.getBranch(), u.getGraduationYear(),
                u.getSkills().stream().map(Skill::getName).sorted().toList());
    }
}
