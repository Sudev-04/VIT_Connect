package com.vitconnect;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Many requests at exactly the same moment (all threads wait at a "starting gate", then go together),
 * checking the database stays correct: no lost likes, no duplicate connections, no failed saves.
 * The first test reproduces a real bug found by the k6 load test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ConcurrencyIntegrationTest {

    private static final int THREADS = 20;

    @Autowired
    TestRestTemplate rest;

    @Autowired
    JdbcTemplate jdbc;

    record Student(long id, String token) {
    }

    @AfterEach
    void cleanUp() {
        // No RESTART IDENTITY: ids keep increasing, as in production (a banned id is never reused).
        jdbc.execute("TRUNCATE users, skills, posts, connections, conversations, notifications, admin_actions CASCADE");
    }

    @Test
    void manyStudentsAddingTheSameNewSkillAtOnceAllSucceed() throws Exception {
        List<Student> students = register(THREADS, "skill");
        List<Integer> statuses = runTogether(students.stream().<Callable<Integer>>map(s -> () ->
                call(HttpMethod.PUT, "/api/users/me", s, Map.of("fullName", "Student",
                        "skills", List.of("brand new skill", "another new skill"))).getStatusCode().value()).toList());

        assertThat(statuses).containsOnly(200);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM skills WHERE name IN ('brand new skill', 'another new skill')",
                Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_skills", Integer.class)).isEqualTo(THREADS * 2);
    }

    @Test
    void simultaneousLikesAreAllCounted() throws Exception {
        List<Student> students = register(THREADS, "like");
        long postId = call(HttpMethod.POST, "/api/posts", students.get(0), Map.of("type", "GENERAL", "content", "Like me"))
                .getBody().get("id").asLong();

        // Every student likes twice at the same moment: likes must be counted exactly once each.
        List<Callable<Integer>> likes = new ArrayList<>();
        for (Student s : students) {
            likes.add(() -> call(HttpMethod.POST, "/api/posts/" + postId + "/like", s, null).getStatusCode().value());
            likes.add(() -> call(HttpMethod.POST, "/api/posts/" + postId + "/like", s, null).getStatusCode().value());
        }
        assertThat(runTogether(likes)).containsOnly(200);

        assertThat(jdbc.queryForObject("SELECT like_count FROM posts WHERE id = ?", Integer.class, postId)).isEqualTo(THREADS);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM post_likes WHERE post_id = ?", Integer.class, postId))
                .isEqualTo(THREADS);
    }

    @Test
    void twoStudentsConnectingToEachOtherAtOnceGiveOneConnection() throws Exception {
        List<Student> students = register(THREADS, "pair");
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < THREADS; i += 2) {
            Student a = students.get(i);
            Student b = students.get(i + 1);
            requests.add(() -> call(HttpMethod.POST, "/api/connections/users/" + b.id(), a, null).getStatusCode().value());
            requests.add(() -> call(HttpMethod.POST, "/api/connections/users/" + a.id(), b, null).getStatusCode().value());
        }
        List<Integer> statuses = runTogether(requests);

        // Each pair: one request creates it; the other either accepts it (201) or is told it already exists (409).
        assertThat(statuses).allMatch(s -> s == 201 || s == 409);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM connections", Integer.class)).isEqualTo(THREADS / 2);
    }

    // ---- helpers ----

    private List<Student> register(int count, String prefix) {
        List<Student> students = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            JsonNode body = call(HttpMethod.POST, "/api/auth/register", null, Map.of(
                    "email", prefix + i + "@vitapstudent.ac.in", "password", "password123",
                    "fullName", "Student " + i, "campus", "AP")).getBody();
            students.add(new Student(body.at("/user/id").asLong(), body.get("token").asText()));
        }
        return students;
    }

    /** Starts every task at the same instant and returns their results. */
    private static <T> List<T> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch gate = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    gate.await();
                    return task.call();
                }));
            }
            gate.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> f : futures) {
                results.add(f.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, Student as, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (as != null) {
            headers.setBearerAuth(as.token());
        }
        return rest.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }
}
