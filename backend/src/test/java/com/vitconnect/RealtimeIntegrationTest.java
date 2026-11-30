package com.vitconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.lang.reflect.Type;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * End-to-end real-time tests: a real server on a random port, real WebSocket connections using
 * STOMP (the same protocol the app uses), and the real async notification thread pool.
 *
 * Unlike the other tests these are NOT rolled back: notifications are only created after a
 * transaction commits. So every table is emptied after each test instead.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RealtimeIntegrationTest {

    private static final Duration WAIT = Duration.ofSeconds(5);

    @LocalServerPort
    int port;

    @Autowired
    TestRestTemplate rest;

    @Autowired
    ObjectMapper json;

    @Autowired
    JdbcTemplate jdbc;

    WebSocketStompClient stomp;
    final List<StompSession> sessions = new ArrayList<>();

    record Student(long id, String token) {
    }

    @BeforeEach
    void setUp() {
        stomp = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(json);
        stomp.setMessageConverter(converter);
    }

    @AfterEach
    void cleanUp() {
        sessions.forEach(s -> {
            if (s.isConnected()) {
                s.disconnect();
            }
        });
        // No RESTART IDENTITY: ids keep increasing, as in production, so a banned id is never handed to a new user.
        jdbc.execute("TRUNCATE users, skills, posts, connections, conversations, notifications, admin_actions CASCADE");
    }

    @Test
    void chatMessagesArriveLiveForEveryMember() throws Exception {
        Student asha = register("Asha Rao", "asha.rt1@vitapstudent.ac.in", "AP");
        Student ravi = register("Ravi Kumar", "ravi.rt1@vitstudent.ac.in", "VELLORE");
        connect(asha, ravi);
        long cid = call(HttpMethod.POST, "/api/conversations/direct/" + ravi.id(), asha, null).get("id").asLong();

        StompSession ashaWs = connectWs(asha.token());
        StompSession raviWs = connectWs(ravi.token());
        BlockingQueue<JsonNode> ashaInbox = subscribe(ashaWs, "/user/queue/messages");
        BlockingQueue<JsonNode> raviInbox = subscribe(raviWs, "/user/queue/messages");

        ashaWs.send("/app/chat.send", Map.of("conversationId", cid, "content", "hello over WebSocket"));

        JsonNode received = raviInbox.poll(WAIT.toSeconds(), TimeUnit.SECONDS);
        assertThat(received).as("Ravi should receive Asha's message live").isNotNull();
        assertThat(received.get("content").asText()).isEqualTo("hello over WebSocket");
        assertThat(received.at("/sender/fullName").asText()).isEqualTo("Asha Rao");
        assertThat(ashaInbox.poll(WAIT.toSeconds(), TimeUnit.SECONDS)).as("sender's other devices update too").isNotNull();

        // A message sent over plain HTTP is delivered live as well.
        call(HttpMethod.POST, "/api/conversations/" + cid + "/messages", ravi, Map.of("content", "reply via REST"));
        JsonNode reply = ashaInbox.poll(WAIT.toSeconds(), TimeUnit.SECONDS);
        assertThat(reply).isNotNull();
        assertThat(reply.get("content").asText()).isEqualTo("reply via REST");
    }

    @Test
    void nonMembersGetAPrivateErrorAndNothingIsDelivered() throws Exception {
        Student asha = register("Asha Rao", "asha.rt2@vitapstudent.ac.in", "AP");
        Student ravi = register("Ravi Kumar", "ravi.rt2@vitapstudent.ac.in", "AP");
        Student intruder = register("Intruder", "intruder.rt2@vitapstudent.ac.in", "AP");
        connect(asha, ravi);
        long cid = call(HttpMethod.POST, "/api/conversations/direct/" + ravi.id(), asha, null).get("id").asLong();

        BlockingQueue<JsonNode> raviInbox = subscribe(connectWs(ravi.token()), "/user/queue/messages");
        StompSession intruderWs = connectWs(intruder.token());
        BlockingQueue<JsonNode> intruderErrors = subscribe(intruderWs, "/user/queue/errors");

        intruderWs.send("/app/chat.send", Map.of("conversationId", cid, "content", "let me in"));

        JsonNode error = intruderErrors.poll(WAIT.toSeconds(), TimeUnit.SECONDS);
        assertThat(error).isNotNull();
        assertThat(error.get("status").asInt()).isEqualTo(404);
        assertThat(raviInbox.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void webSocketRefusesMissingOrInvalidTokens() {
        assertThatThrownBy(() -> connectWs(null)).isInstanceOf(ExecutionException.class);
        assertThatThrownBy(() -> connectWs("not.a.valid.token")).isInstanceOf(ExecutionException.class);
    }

    @Test
    void bannedUserIsCutOffFromLiveChatImmediately() throws Exception {
        Student admin = register("Test Admin", "test.admin@vitapstudent.ac.in", "AP");
        Student asha = register("Asha Rao", "asha.rt5@vitapstudent.ac.in", "AP");
        Student ravi = register("Ravi Kumar", "ravi.rt5@vitapstudent.ac.in", "AP");
        connect(asha, ravi);
        long cid = call(HttpMethod.POST, "/api/conversations/direct/" + ravi.id(), asha, null).get("id").asLong();
        StompSession ashaWs = connectWs(asha.token());
        BlockingQueue<JsonNode> raviInbox = subscribe(connectWs(ravi.token()), "/user/queue/messages");

        call(HttpMethod.POST, "/api/admin/users/" + asha.id() + "/ban", admin, null);
        ashaWs.send("/app/chat.send", Map.of("conversationId", cid, "content", "sent after the ban"));

        assertThat(raviInbox.poll(1, TimeUnit.SECONDS)).as("an open connection can't send once banned").isNull();
        assertThatThrownBy(() -> connectWs(asha.token())).as("and can't reconnect")
                .isInstanceOf(ExecutionException.class);
    }

    @Test
    void likesAndCommentsNotifyTheAuthorLiveInTheBackground() throws Exception {
        Student asha = register("Asha Rao", "asha.rt3@vitapstudent.ac.in", "AP");
        Student ravi = register("Ravi Kumar", "ravi.rt3@vitbhopal.ac.in", "BHOPAL");
        long postId = call(HttpMethod.POST, "/api/posts", asha, Map.of("type", "GENERAL", "content", "Demo day!"))
                .get("id").asLong();
        BlockingQueue<JsonNode> ashaNotifications = subscribe(connectWs(asha.token()), "/user/queue/notifications");

        call(HttpMethod.POST, "/api/posts/" + postId + "/like", ravi, null);
        JsonNode liked = ashaNotifications.poll(WAIT.toSeconds(), TimeUnit.SECONDS);
        assertThat(liked).as("live notification for the like").isNotNull();
        assertThat(liked.get("type").asText()).isEqualTo("POST_LIKED");
        assertThat(liked.get("message").asText()).isEqualTo("Ravi Kumar liked your post");
        assertThat(liked.get("postId").asLong()).isEqualTo(postId);

        call(HttpMethod.POST, "/api/posts/" + postId + "/like", asha, null); // liking your own post: no notification
        call(HttpMethod.POST, "/api/posts/" + postId + "/comments", ravi, Map.of("content", "Congrats!"));
        JsonNode commented = ashaNotifications.poll(WAIT.toSeconds(), TimeUnit.SECONDS);
        assertThat(commented).isNotNull();
        assertThat(commented.get("type").asText()).isEqualTo("POST_COMMENTED");

        await().atMost(WAIT).until(() -> unreadCount(asha) == 2);
        assertThat(ashaNotifications.poll(500, TimeUnit.MILLISECONDS)).as("no notification for the self-like").isNull();

        call(HttpMethod.POST, "/api/notifications/read-all", asha, null);
        assertThat(unreadCount(asha)).isZero();
    }

    @Test
    void connectionRequestsAndAcceptsNotifyTheOtherStudent() throws Exception {
        Student asha = register("Asha Rao", "asha.rt4@vitapstudent.ac.in", "AP");
        Student ravi = register("Ravi Kumar", "ravi.rt4@vitstudent.ac.in", "CHENNAI");
        BlockingQueue<JsonNode> ashaNotifications = subscribe(connectWs(asha.token()), "/user/queue/notifications");
        BlockingQueue<JsonNode> raviNotifications = subscribe(connectWs(ravi.token()), "/user/queue/notifications");

        long connectionId = call(HttpMethod.POST, "/api/connections/users/" + ravi.id(), asha, null).get("id").asLong();
        JsonNode request = raviNotifications.poll(WAIT.toSeconds(), TimeUnit.SECONDS);
        assertThat(request).isNotNull();
        assertThat(request.get("type").asText()).isEqualTo("CONNECTION_REQUEST");
        assertThat(request.at("/actor/fullName").asText()).isEqualTo("Asha Rao");

        call(HttpMethod.POST, "/api/connections/" + connectionId + "/accept", ravi, null);
        JsonNode accepted = ashaNotifications.poll(WAIT.toSeconds(), TimeUnit.SECONDS);
        assertThat(accepted).isNotNull();
        assertThat(accepted.get("type").asText()).isEqualTo("CONNECTION_ACCEPTED");
        assertThat(accepted.get("message").asText()).isEqualTo("Ravi Kumar accepted your connection request");
    }

    // ---- helpers ----

    private Student register(String name, String email, String campus) {
        JsonNode body = call(HttpMethod.POST, "/api/auth/register", null,
                Map.of("email", email, "password", "password123", "fullName", name, "campus", campus));
        return new Student(body.at("/user/id").asLong(), body.get("token").asText());
    }

    private void connect(Student from, Student to) {
        long id = call(HttpMethod.POST, "/api/connections/users/" + to.id(), from, null).get("id").asLong();
        call(HttpMethod.POST, "/api/connections/" + id + "/accept", to, null);
    }

    private long unreadCount(Student s) {
        return call(HttpMethod.GET, "/api/notifications/unread-count", s, null).get("count").asLong();
    }

    private JsonNode call(HttpMethod method, String path, Student as, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (as != null) {
            headers.setBearerAuth(as.token());
        }
        ResponseEntity<JsonNode> res = rest.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
        assertThat(res.getStatusCode().is2xxSuccessful()).as("%s %s -> %s %s", method, path, res.getStatusCode(),
                res.getBody()).isTrue();
        return res.getBody();
    }

    private StompSession connectWs(String token) throws Exception {
        StompHeaders connectHeaders = new StompHeaders();
        if (token != null) {
            connectHeaders.add("Authorization", "Bearer " + token);
        }
        StompSession session = stomp.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(),
                connectHeaders, new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
        sessions.add(session);
        return session;
    }

    private BlockingQueue<JsonNode> subscribe(StompSession session, String destination) throws InterruptedException {
        BlockingQueue<JsonNode> queue = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return JsonNode.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                queue.add((JsonNode) payload);
            }
        });
        Thread.sleep(300); // let the SUBSCRIBE frame reach the server before anything is sent
        return queue;
    }
}
