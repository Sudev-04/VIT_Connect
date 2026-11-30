package com.vitconnect.admin;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.vitconnect.user.Campus;
import com.vitconnect.user.Role;

/** Response bodies for the admin API. */
public final class AdminDtos {

    private AdminDtos() {
    }

    public record StatsResponse(long users, long bannedUsers, long newUsersLast7Days, long posts, long comments,
            long messages, Map<Campus, Long> usersByCampus) {
    }

    /** One row in the admin's user list. Unlike public profiles, this includes the email and ban status. */
    public record AdminUserRow(Long id, String fullName, String email, Campus campus, String branch,
            Integer graduationYear, Role role, Instant bannedAt, Instant createdAt, long postCount) {

        @JsonProperty("banned")
        public boolean banned() {
            return bannedAt != null;
        }
    }

    public record AdminActionResponse(Long id, String adminEmail, AdminAction.Type action, String targetType,
            Long targetId, String summary, Instant createdAt) {

        static AdminActionResponse from(AdminAction a) {
            return new AdminActionResponse(a.getId(), a.getAdminEmail(), a.getAction(), a.getTargetType(),
                    a.getTargetId(), a.getSummary(), a.getCreatedAt());
        }
    }
}
