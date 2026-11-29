package com.vitconnect;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.vitconnect.user.Campus;

class PostIntegrationTest extends IntegrationTest {

    @Test
    void createGeneralPost() throws Exception {
        Student asha = student("Asha Rao");
        postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "  Won the VIT-AP hackathon!  ",
                "skills", List.of("ML")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("Won the VIT-AP hackathon!"))
                .andExpect(jsonPath("$.author.fullName").value("Asha Rao"))
                .andExpect(jsonPath("$.author.campus").value("AP"))
                .andExpect(jsonPath("$.skills", contains("ml")))
                .andExpect(jsonPath("$.likeCount").value(0))
                .andExpect(jsonPath("$.commentCount").value(0))
                .andExpect(jsonPath("$.likedByMe").value(false))
                .andExpect(jsonPath("$.teamStatus").value(nullValue()));
    }

    @Test
    void teamRequestNeedsTitleAndTeamSize() throws Exception {
        Student asha = student("Asha Rao");
        postJson("/api/posts", asha, Map.of("type", "TEAM_REQUEST", "content", "Need devs"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("A team request needs a title and the number of people needed"));
    }

    @Test
    void createTeamRequest() throws Exception {
        Student asha = student("Asha Rao");
        postJson("/api/posts", asha, teamRequest("Smart India Hackathon team", List.of("React Native", "Spring Boot")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("TEAM_REQUEST"))
                .andExpect(jsonPath("$.title").value("Smart India Hackathon team"))
                .andExpect(jsonPath("$.eventName").value("SIH 2026"))
                .andExpect(jsonPath("$.teamSizeNeeded").value(2))
                .andExpect(jsonPath("$.teamStatus").value("OPEN"))
                .andExpect(jsonPath("$.skills", contains("react native", "spring boot")));
    }

    @Test
    void feedIsNewestFirstAndPagesWithACursor() throws Exception {
        Student asha = student("Asha Rao");
        for (int i = 1; i <= 5; i++) {
            postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "post " + i));
        }

        JsonNode page1 = read(get("/api/posts?limit=2", asha)
                .andExpect(jsonPath("$.items[*].content", contains("post 5", "post 4"))));
        String cursor1 = page1.get("nextCursor").asText();

        JsonNode page2 = read(get("/api/posts?limit=2&before=" + cursor1, asha)
                .andExpect(jsonPath("$.items[*].content", contains("post 3", "post 2"))));
        String cursor2 = page2.get("nextCursor").asText();

        get("/api/posts?limit=2&before=" + cursor2, asha)
                .andExpect(jsonPath("$.items[*].content", contains("post 1")))
                .andExpect(jsonPath("$.nextCursor").value(nullValue()));
    }

    @Test
    void feedFilters() throws Exception {
        Student asha = student("Asha Rao", Campus.AP);
        Student meera = student("Meera Iyer", Campus.BHOPAL);
        postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "hello from AP"));
        postJson("/api/posts", asha, teamRequest("Android team", List.of("Kotlin")));
        long closedId = read(postJson("/api/posts", meera, teamRequest("Web team", List.of("React")))).get("id").asLong();
        patchJson("/api/posts/" + closedId + "/team-status", meera, Map.of("status", "CLOSED"));

        get("/api/posts?type=TEAM_REQUEST", asha)
                .andExpect(jsonPath("$.items[*].title", containsInAnyOrder("Android team", "Web team")));
        get("/api/posts?skill=react", asha).andExpect(jsonPath("$.items[*].title", contains("Web team")));
        get("/api/posts?campus=BHOPAL", asha).andExpect(jsonPath("$.items", hasSize(1)));
        get("/api/posts?authorId=" + asha.id(), meera).andExpect(jsonPath("$.items", hasSize(2)));
        get("/api/posts?type=TEAM_REQUEST&teamStatus=OPEN", asha)
                .andExpect(jsonPath("$.items[*].title", contains("Android team")));
    }

    @Test
    void connectionsOnlyFeedShowsMineAndMyConnections() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar", Campus.CHENNAI);
        Student stranger = student("Stranger");
        long connectionId = read(postJson("/api/connections/users/" + ravi.id(), asha, null)).get("id").asLong();
        postJson("/api/connections/" + connectionId + "/accept", ravi, null);

        postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "mine"));
        postJson("/api/posts", ravi, Map.of("type", "GENERAL", "content", "from my connection"));
        postJson("/api/posts", stranger, Map.of("type", "GENERAL", "content", "from a stranger"));

        get("/api/posts?connectionsOnly=true", asha)
                .andExpect(jsonPath("$.items[*].content", contains("from my connection", "mine")));
        get("/api/posts", asha).andExpect(jsonPath("$.items", hasSize(3)));
    }

    @Test
    void likingIsIdempotentAndCounted() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        Student meera = student("Meera Iyer");
        long postId = read(postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "like me"))).get("id").asLong();

        postJson("/api/posts/" + postId + "/like", ravi, null).andExpect(jsonPath("$.likeCount").value(1));
        postJson("/api/posts/" + postId + "/like", ravi, null).andExpect(jsonPath("$.likeCount").value(1));
        postJson("/api/posts/" + postId + "/like", meera, null).andExpect(jsonPath("$.likeCount").value(2));

        get("/api/posts/" + postId, ravi).andExpect(jsonPath("$.likedByMe").value(true))
                .andExpect(jsonPath("$.likeCount").value(2));
        get("/api/posts/" + postId, asha).andExpect(jsonPath("$.likedByMe").value(false));
        get("/api/posts", ravi).andExpect(jsonPath("$.items[0].likedByMe").value(true));

        deleteAs("/api/posts/" + postId + "/like", ravi).andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.liked").value(false));
        deleteAs("/api/posts/" + postId + "/like", ravi).andExpect(jsonPath("$.likeCount").value(1));
        postJson("/api/posts/999999/like", ravi, null).andExpect(status().isNotFound());
    }

    @Test
    void commentsAreCountedListedAndDeletable() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        Student meera = student("Meera Iyer");
        long postId = read(postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "thoughts?"))).get("id").asLong();

        long first = read(postJson("/api/posts/" + postId + "/comments", ravi, Map.of("content", "first!"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author.fullName").value("Ravi Kumar"))).get("id").asLong();
        postJson("/api/posts/" + postId + "/comments", meera, Map.of("content", "second"));
        postJson("/api/posts/" + postId + "/comments", meera, Map.of("content", " ")).andExpect(status().isBadRequest());

        get("/api/posts/" + postId + "/comments", asha)
                .andExpect(jsonPath("$.content[*].content", contains("first!", "second")))
                .andExpect(jsonPath("$.totalElements").value(2));
        get("/api/posts/" + postId, asha).andExpect(jsonPath("$.commentCount").value(2));

        deleteAs("/api/comments/" + first, meera).andExpect(status().isForbidden());
        deleteAs("/api/comments/" + first, asha).andExpect(status().isNoContent()); // post author may moderate
        get("/api/posts/" + postId, asha).andExpect(jsonPath("$.commentCount").value(1));
    }

    @Test
    void onlyTheAuthorCanDeleteOrCloseAPost() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        long teamPost = read(postJson("/api/posts", asha, teamRequest("ML team", List.of("PyTorch")))).get("id").asLong();
        long generalPost = read(postJson("/api/posts", asha, Map.of("type", "GENERAL", "content", "hi"))).get("id").asLong();

        deleteAs("/api/posts/" + teamPost, ravi).andExpect(status().isForbidden());
        patchJson("/api/posts/" + teamPost + "/team-status", ravi, Map.of("status", "CLOSED"))
                .andExpect(status().isForbidden());
        patchJson("/api/posts/" + teamPost + "/team-status", asha, Map.of("status", "CLOSED"))
                .andExpect(jsonPath("$.teamStatus").value("CLOSED"));
        patchJson("/api/posts/" + generalPost + "/team-status", asha, Map.of("status", "CLOSED"))
                .andExpect(status().isBadRequest());

        postJson("/api/posts/" + teamPost + "/like", ravi, null);
        postJson("/api/posts/" + teamPost + "/comments", ravi, Map.of("content", "count me in"));
        deleteAs("/api/posts/" + teamPost, asha).andExpect(status().isNoContent());
        get("/api/posts/" + teamPost, asha).andExpect(status().isNotFound());
    }

    @Test
    void badCursorIsRejected() throws Exception {
        Student asha = student("Asha Rao");
        get("/api/posts?before=not-a-cursor", asha)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid cursor"));
    }

    private static Map<String, Object> teamRequest(String title, List<String> skills) {
        return Map.of("type", "TEAM_REQUEST", "title", title, "content", "Looking for teammates",
                "eventName", "SIH 2026", "teamSizeNeeded", 2, "skills", skills);
    }
}
