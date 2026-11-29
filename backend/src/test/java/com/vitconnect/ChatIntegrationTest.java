package com.vitconnect;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.vitconnect.user.Campus;

/** Chat over REST. Live WebSocket delivery is covered by RealtimeIntegrationTest. */
class ChatIntegrationTest extends IntegrationTest {

    @Test
    void directChatNeedsAConnectionAndIsReused() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar", Campus.VELLORE);

        postJson("/api/conversations/direct/" + ravi.id(), asha, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("You can only message your connections"));

        connect(asha, ravi);
        long id = read(postJson("/api/conversations/direct/" + ravi.id(), asha, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("DIRECT"))
                .andExpect(jsonPath("$.title").value("Ravi Kumar"))
                .andExpect(jsonPath("$.members", hasSize(2)))).get("id").asLong();

        // Opening it again (from either side) returns the same conversation.
        postJson("/api/conversations/direct/" + asha.id(), ravi, null).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Asha Rao"));
        postJson("/api/conversations/direct/" + asha.id(), asha, null).andExpect(status().isBadRequest());
    }

    @Test
    void historyIsNewestFirstAndUnreadCountsWork() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        Student stranger = student("Stranger");
        connect(asha, ravi);
        long cid = read(postJson("/api/conversations/direct/" + ravi.id(), asha, null)).get("id").asLong();

        postJson("/api/conversations/" + cid + "/messages", asha, Map.of("content", "one")).andExpect(status().isCreated());
        long second = read(postJson("/api/conversations/" + cid + "/messages", asha, Map.of("content", "two"))).get("id").asLong();
        long third = read(postJson("/api/conversations/" + cid + "/messages", asha, Map.of("content", "three"))).get("id").asLong();

        get("/api/conversations/" + cid + "/messages", ravi)
                .andExpect(jsonPath("$[*].content", contains("three", "two", "one")))
                .andExpect(jsonPath("$[0].sender.fullName").value("Asha Rao"));
        get("/api/conversations/" + cid + "/messages?before=" + second, ravi)
                .andExpect(jsonPath("$[*].content", contains("one")));

        get("/api/conversations", ravi)
                .andExpect(jsonPath("$[0].lastMessage").value("three"))
                .andExpect(jsonPath("$[0].unreadCount").value(3));
        get("/api/conversations", asha).andExpect(jsonPath("$[0].unreadCount").value(0)); // own messages aren't unread

        postJson("/api/conversations/" + cid + "/read", ravi, Map.of("messageId", third)).andExpect(status().isNoContent());
        get("/api/conversations", ravi).andExpect(jsonPath("$[0].unreadCount").value(0));

        get("/api/conversations/" + cid + "/messages", stranger).andExpect(status().isNotFound());
        postJson("/api/conversations/" + cid + "/messages", stranger, Map.of("content", "hi")).andExpect(status().isNotFound());
        postJson("/api/conversations/" + cid + "/messages", asha, Map.of("content", "   ")).andExpect(status().isBadRequest());
    }

    @Test
    void groupChatsOnlyIncludeConnections() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        Student meera = student("Meera Iyer", Campus.BHOPAL);
        Student stranger = student("Stranger");
        connect(asha, ravi);
        connect(meera, asha);

        postJson("/api/conversations/groups", asha, Map.of("title", "SIH team", "memberIds", List.of(ravi.id(), stranger.id())))
                .andExpect(status().isBadRequest());

        long gid = read(postJson("/api/conversations/groups", asha,
                Map.of("title", "SIH team", "memberIds", List.of(ravi.id(), meera.id())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("GROUP"))
                .andExpect(jsonPath("$.title").value("SIH team"))
                .andExpect(jsonPath("$.members", hasSize(3)))).get("id").asLong();

        postJson("/api/conversations/" + gid + "/messages", ravi, Map.of("content", "Let's meet at 5"));
        get("/api/conversations", meera)
                .andExpect(jsonPath("$[0].title").value("SIH team"))
                .andExpect(jsonPath("$[0].lastMessage").value("Let's meet at 5"))
                .andExpect(jsonPath("$[0].unreadCount").value(1));
    }

    private void connect(Student from, Student to) throws Exception {
        long id = read(postJson("/api/connections/users/" + to.id(), from, null)).get("id").asLong();
        postJson("/api/connections/" + id + "/accept", to, null).andExpect(status().isOk());
    }
}
