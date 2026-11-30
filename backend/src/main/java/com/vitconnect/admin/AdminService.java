package com.vitconnect.admin;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vitconnect.admin.AdminDtos.AdminActionResponse;
import com.vitconnect.admin.AdminDtos.AdminUserRow;
import com.vitconnect.admin.AdminDtos.StatsResponse;
import com.vitconnect.auth.AccountGuard;
import com.vitconnect.auth.AuthUser;
import com.vitconnect.common.PageResponse;
import com.vitconnect.common.error.ApiException;
import com.vitconnect.user.Campus;
import com.vitconnect.user.User;
import com.vitconnect.user.UserRepository;

import jakarta.persistence.EntityManager;

/** Moderation: platform stats, the full user list, bans and account deletion. Every change is audited. */
@Service
public class AdminService {

    private static final int MAX_PAGE_SIZE = 50;

    private final UserRepository users;
    private final AdminUserRepository adminUsers;
    private final AdminActionRepository actions;
    private final AuditLog auditLog;
    private final AccountGuard accountGuard;
    private final JdbcTemplate jdbc;
    private final EntityManager em;

    public AdminService(UserRepository users, AdminUserRepository adminUsers, AdminActionRepository actions,
            AuditLog auditLog, AccountGuard accountGuard, JdbcTemplate jdbc, EntityManager em) {
        this.users = users;
        this.adminUsers = adminUsers;
        this.actions = actions;
        this.auditLog = auditLog;
        this.accountGuard = accountGuard;
        this.jdbc = jdbc;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public StatsResponse stats() {
        // One round trip for all the totals instead of six separate COUNT queries.
        StatsResponse totals = jdbc.queryForObject("""
                SELECT (SELECT count(*) FROM users)                                              AS users,
                       (SELECT count(*) FROM users WHERE banned_at IS NOT NULL)                  AS banned,
                       (SELECT count(*) FROM users WHERE created_at > now() - interval '7 days') AS new_users,
                       (SELECT count(*) FROM posts)                                              AS posts,
                       (SELECT count(*) FROM comments)                                           AS comments,
                       (SELECT count(*) FROM messages)                                           AS messages
                """, (rs, i) -> new StatsResponse(rs.getLong("users"), rs.getLong("banned"),
                rs.getLong("new_users"), rs.getLong("posts"), rs.getLong("comments"), rs.getLong("messages"), null));
        Map<Campus, Long> byCampus = new EnumMap<>(Campus.class);
        for (Campus c : Campus.values()) {
            byCampus.put(c, 0L);
        }
        jdbc.query("SELECT campus, count(*) AS n FROM users GROUP BY campus",
                rs -> { byCampus.put(Campus.valueOf(rs.getString("campus")), rs.getLong("n")); });
        return new StatsResponse(totals.users(), totals.bannedUsers(), totals.newUsersLast7Days(), totals.posts(),
                totals.comments(), totals.messages(), byCampus);
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserRow> users(String q, boolean bannedOnly, int page, int size) {
        String pattern = q == null || q.isBlank() ? "%" : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.from(adminUsers.search(pattern, bannedOnly, pageable), row -> row);
    }

    @Transactional
    public AdminUserRow ban(AuthUser admin, Long userId) {
        User target = moderatable(admin, userId);
        if (!target.isBanned()) {
            target.setBannedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
            auditLog.record(admin, AdminAction.Type.BAN_USER, "USER", userId, "Banned " + describe(target));
        }
        accountGuard.block(userId); // their current token stops working on the next request
        return row(target);
    }

    @Transactional
    public AdminUserRow unban(AuthUser admin, Long userId) {
        User target = moderatable(admin, userId);
        if (target.isBanned()) {
            target.setBannedAt(null);
            auditLog.record(admin, AdminAction.Type.UNBAN_USER, "USER", userId, "Unbanned " + describe(target));
        }
        accountGuard.unblock(userId);
        return row(target);
    }

    /**
     * Permanently removes an account. ON DELETE CASCADE removes their posts, comments, likes, connections,
     * messages and notifications. Two things cascades can't do are handled here first:
     * the like/comment counters on OTHER people's posts, and 1:1 chats that would be left with one member.
     */
    @Transactional
    public void deleteUser(AuthUser admin, Long userId) {
        User target = moderatable(admin, userId);
        String summary = "Deleted account " + describe(target);
        em.flush(); // write pending changes before plain SQL runs in the same transaction
        jdbc.update("""
                UPDATE posts p SET like_count = p.like_count - 1
                FROM post_likes l
                WHERE l.post_id = p.id AND l.user_id = ? AND p.author_id <> ?
                """, userId, userId);
        jdbc.update("""
                UPDATE posts p SET comment_count = p.comment_count - c.n
                FROM (SELECT post_id, count(*) AS n FROM comments WHERE author_id = ? GROUP BY post_id) c
                WHERE c.post_id = p.id AND p.author_id <> ?
                """, userId, userId);
        jdbc.update("""
                DELETE FROM conversations
                WHERE type = 'DIRECT'
                  AND id IN (SELECT conversation_id FROM conversation_members WHERE user_id = ?)
                """, userId);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
        em.clear(); // drop now-deleted rows (their posts, comments...) from Hibernate's cache
        auditLog.record(admin, AdminAction.Type.DELETE_USER, "USER", userId, summary);
        accountGuard.block(userId);
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminActionResponse> actions(int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
        return PageResponse.from(actions.findAllByOrderByIdDesc(pageable), AdminActionResponse::from);
    }

    /** Admins can act on students only: not on themselves and not on other admins. */
    private User moderatable(AuthUser admin, Long userId) {
        User target = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        if (target.getId().equals(admin.id())) {
            throw ApiException.badRequest("You can't do this to your own account");
        }
        if (target.isAdmin()) {
            throw ApiException.forbidden("Admins can't be banned or deleted. Remove them from ADMIN_EMAILS first.");
        }
        return target;
    }

    private static String describe(User u) {
        return u.getFullName() + " (" + u.getEmail() + ")";
    }

    private AdminUserRow row(User u) {
        long posts = jdbc.queryForObject("SELECT count(*) FROM posts WHERE author_id = ?", Long.class, u.getId());
        return new AdminUserRow(u.getId(), u.getFullName(), u.getEmail(), u.getCampus(), u.getBranch(),
                u.getGraduationYear(), u.getRole(), u.getBannedAt(), u.getCreatedAt(), posts);
    }
}
