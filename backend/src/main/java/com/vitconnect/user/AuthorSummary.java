package com.vitconnect.user;

/** The small author card shown on posts and comments (no skills, so it never triggers extra queries). */
public record AuthorSummary(Long id, String fullName, Campus campus, String branch, Integer graduationYear) {

    public static AuthorSummary from(User u) {
        return new AuthorSummary(u.getId(), u.getFullName(), u.getCampus(), u.getBranch(), u.getGraduationYear());
    }
}
