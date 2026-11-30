package com.vitconnect.user;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.Join;

/**
 * Building blocks for the people-search query. Each filter returns null when it isn't used,
 * and Spring Data leaves it out of the WHERE clause, so one search endpoint handles
 * any combination of name / skill / branch / year.
 */
final class UserSpecifications {

    private UserSpecifications() {
    }

    static Specification<User> nameContains(String q) {
        return (root, query, cb) -> isBlank(q) ? null
                : cb.like(cb.lower(root.get("fullName")), "%" + q.trim().toLowerCase(Locale.ROOT) + "%");
    }

    /** Banned accounts don't show up in people search. */
    static Specification<User> notBanned() {
        return (root, query, cb) -> cb.isNull(root.get("bannedAt"));
    }

    static Specification<User> hasSkill(String skill) {
        return (root, query, cb) -> {
            if (isBlank(skill)) {
                return null;
            }
            Join<User, Skill> skills = root.join("skills");
            return cb.equal(skills.get("name"), Skill.normalize(skill));
        };
    }

    static Specification<User> onCampus(Campus campus) {
        return (root, query, cb) -> campus == null ? null : cb.equal(root.get("campus"), campus);
    }

    static Specification<User> branchEquals(String branch) {
        return (root, query, cb) -> isBlank(branch) ? null
                : cb.equal(cb.lower(root.get("branch")), branch.trim().toLowerCase(Locale.ROOT));
    }

    static Specification<User> graduatesIn(Integer year) {
        return (root, query, cb) -> year == null ? null : cb.equal(root.get("graduationYear"), year);
    }

    static Specification<User> notUser(Long userId) {
        return (root, query, cb) -> userId == null ? null : cb.notEqual(root.get("id"), userId);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
