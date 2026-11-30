package com.vitconnect;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.vitconnect.admin.AdminRoleSync;
import com.vitconnect.user.Campus;

/** The admin role: who gets it, what admins can do, and that every action is audited. */
class AdminIntegrationTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AdminRoleSync roleSync;

    @Test
    void onlyListedEmailsBecomeAdmins() throws Exception {
        Student admin = admin();
        Student asha = student("Asha");

        get("/api/users/me", admin).andExpect(jsonPath("$.role").value("ADMIN"));
        get("/api/users/me", asha).andExpect(jsonPath("$.role").value("STUDENT"));
    }

    @Test
    void studentsCannotUseTheAdminApi() throws Exception {
        Student asha = student("Asha");

        get("/api/admin/stats", asha).andExpect(status().isForbidden());
        get("/api/admin/users", asha).andExpect(status().isForbidden());
        get("/api/admin/stats", null).andExpect(status().isUnauthorized());
    }

    @Test
    void statsCountUsersPostsAndCampuses() throws Exception {
        Student admin = admin();
        JsonNode before = read(get("/api/admin/stats", admin).andExpect(status().isOk()));

        Student asha = student("Asha", Campus.AP);
        student("Vikram", Campus.VELLORE);
        long postId = read(postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "hi"))).get("id").asLong();
        postJson("/api/posts/" + postId + "/comments", asha, Map.of("content", "first"));

        JsonNode after = read(get("/api/admin/stats", admin));
        assertThat(after.get("users").asLong() - before.get("users").asLong()).isEqualTo(2);
        assertThat(after.get("posts").asLong() - before.get("posts").asLong()).isEqualTo(1);
        assertThat(after.get("comments").asLong() - before.get("comments").asLong()).isEqualTo(1);
        assertThat(after.at("/usersByCampus/VELLORE").asLong() - before.at("/usersByCampus/VELLORE").asLong())
                .isEqualTo(1);
    }

    @Test
    void adminCanSearchAllAccountsByNameOrEmail() throws Exception {
        Student admin = admin();
        Student zara = student("Zara Quintessa");
        postJson("/api/posts", zara, Map.of("type", "GENERAL", "content", "one"));

        get("/api/admin/users?q=quintessa", admin)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(zara.id()))
                .andExpect(jsonPath("$.content[0].email", containsString("@vitapstudent.ac.in")))
                .andExpect(jsonPath("$.content[0].postCount").value(1))
                .andExpect(jsonPath("$.content[0].banned").value(false));
    }

    @Test
    void banLogsTheUserOutBlocksLoginAndHidesThemUntilUnbanned() throws Exception {
        Student admin = admin();
        Student bob = register("bob.banned@vitapstudent.ac.in", "Bob Bannable", Campus.AP);
        Student asha = student("Asha");

        postJson("/api/admin/users/" + bob.id() + "/ban", admin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.banned").value(true));

        get("/api/users/me", bob).andExpect(status().isUnauthorized());           // old token stops working
        login("bob.banned@vitapstudent.ac.in").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail", containsString("suspended")));
        get("/api/users?q=bannable", asha).andExpect(jsonPath("$.content", hasSize(0)));
        get("/api/admin/users?bannedOnly=true&q=bannable", admin).andExpect(jsonPath("$.content", hasSize(1)));

        postJson("/api/admin/users/" + bob.id() + "/unban", admin, null).andExpect(jsonPath("$.banned").value(false));
        login("bob.banned@vitapstudent.ac.in").andExpect(status().isOk());
        get("/api/users/me", bob).andExpect(status().isOk());
    }

    @Test
    void adminsCannotBeBannedOrDeleted() throws Exception {
        Student admin = admin();
        Student other = register("second.admin@vitapstudent.ac.in", "Second Admin", Campus.AP);

        postJson("/api/admin/users/" + admin.id() + "/ban", admin, null).andExpect(status().isBadRequest());
        postJson("/api/admin/users/" + other.id() + "/ban", admin, null).andExpect(status().isForbidden());
        deleteAs("/api/admin/users/" + other.id(), admin).andExpect(status().isForbidden());
    }

    @Test
    void deletingAUserRemovesTheirContentAndFixesCountersOnOtherPosts() throws Exception {
        Student admin = admin();
        Student asha = student("Asha");
        Student bob = student("Bob");
        long ashaPost = read(postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "mine"))).get("id").asLong();
        long bobPost = read(postJson("/api/posts", bob, Map.of("type", "GENERAL", "content", "spam"))).get("id").asLong();
        postJson("/api/posts/" + ashaPost + "/like", bob, null);
        postJson("/api/posts/" + ashaPost + "/comments", bob, Map.of("content", "spam comment"));
        long connectionId = read(postJson("/api/connections/users/" + bob.id(), asha, null)).get("id").asLong();
        postJson("/api/connections/" + connectionId + "/accept", bob, null);
        long chat = read(postJson("/api/conversations/direct/" + bob.id(), asha, null)).get("id").asLong();
        postJson("/api/conversations/" + chat + "/messages", bob, Map.of("content", "hey"));

        deleteAs("/api/admin/users/" + bob.id(), admin).andExpect(status().isNoContent());

        get("/api/posts/" + ashaPost, asha)
                .andExpect(jsonPath("$.likeCount").value(0))
                .andExpect(jsonPath("$.commentCount").value(0));
        get("/api/posts/" + bobPost, asha).andExpect(status().isNotFound());
        get("/api/conversations", asha).andExpect(jsonPath("$", hasSize(0)));
        get("/api/users/me", bob).andExpect(status().isUnauthorized());
        get("/api/admin/actions", admin)
                .andExpect(jsonPath("$.content[0].action").value("DELETE_USER"))
                .andExpect(jsonPath("$.content[0].summary", containsString("Bob")));
    }

    @Test
    void adminCanDeleteAnyPostOrCommentAndItIsAudited() throws Exception {
        Student admin = admin();
        Student asha = student("Asha");
        Student bob = student("Bob");
        Student carol = student("Carol");
        long postId = read(postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "rule-breaking post")))
                .get("id").asLong();
        long commentId = read(postJson("/api/posts/" + postId + "/comments", bob, Map.of("content", "rude comment")))
                .get("id").asLong();

        deleteAs("/api/posts/" + postId, carol).andExpect(status().isForbidden());   // students still can't
        deleteAs("/api/comments/" + commentId, admin).andExpect(status().isNoContent());
        get("/api/posts/" + postId, asha).andExpect(jsonPath("$.commentCount").value(0));
        deleteAs("/api/posts/" + postId, admin).andExpect(status().isNoContent());

        get("/api/admin/actions", admin)
                .andExpect(jsonPath("$.content[0].action").value("DELETE_POST"))
                .andExpect(jsonPath("$.content[0].summary", containsString("rule-breaking post")))
                .andExpect(jsonPath("$.content[1].action").value("DELETE_COMMENT"))
                .andExpect(jsonPath("$.content[1].adminEmail").value("test.admin@vitapstudent.ac.in"));
    }

    @Test
    void roleSyncDemotesAccountsNotInAdminEmails() throws Exception {
        Student asha = student("Asha");
        Student admin = admin();
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", asha.id());

        roleSync.sync();

        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, asha.id()))
                .isEqualTo("STUDENT");
        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, admin.id()))
                .isEqualTo("ADMIN");
    }

    private org.springframework.test.web.servlet.ResultActions login(String email) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", "password123"))));
    }
}
