package com.vitconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.List;
import java.util.Map;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

/**
 * Guards against the "N+1 queries" problem: loading a list of N items and then running one extra
 * query per item to fetch its skills. These tests count the SQL statements each request runs,
 * so if someone breaks the batching, the build fails instead of the app quietly getting slow.
 */
class QueryCountTest extends IntegrationTest {

    private static final int ITEMS = 15;

    @Autowired
    EntityManagerFactory emf;

    @Autowired
    EntityManager em;

    Statistics stats;

    @BeforeEach
    void enableStats() {
        stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
    }

    @Test
    void feedPageRunsAConstantNumberOfQueries() throws Exception {
        Student reader = student("Reader");
        for (int i = 0; i < ITEMS; i++) {
            Student author = student("Author " + i);
            postJson("/api/posts", author, Map.of("type", "GENERAL", "content", "post " + i,
                    "skills", List.of("skill-a-" + i, "skill-b-" + i)));
        }
        long statements = countStatements(() -> get("/api/posts?limit=" + ITEMS, reader)
                .andExpect(jsonPath("$.items", hasSize(ITEMS))));
        System.out.printf("[query-count] feed page with %d posts: %d SQL statements%n", ITEMS, statements);
        assertThat(statements).isLessThanOrEqualTo(4);
    }

    @Test
    void peopleSearchRunsAConstantNumberOfQueries() throws Exception {
        Student searcher = student("Searcher");
        for (int i = 0; i < ITEMS; i++) {
            Student s = student("Dev " + i);
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/users/me")
                    .header("Authorization", "Bearer " + s.token())
                    .contentType("application/json")
                    .content(json.writeValueAsString(Map.of("fullName", "Dev " + i,
                            "skills", List.of("java", "extra-" + i)))));
        }
        long statements = countStatements(() -> get("/api/users?skill=java&size=" + ITEMS, searcher)
                .andExpect(jsonPath("$.content", hasSize(ITEMS))));
        System.out.printf("[query-count] people search with %d results: %d SQL statements%n", ITEMS, statements);
        assertThat(statements).isLessThanOrEqualTo(4);
    }

    interface Call {
        void run() throws Exception;
    }

    /** Clears Hibernate's cache first so nothing is served from memory, then counts SQL statements. */
    private long countStatements(Call call) throws Exception {
        em.flush();
        em.clear();
        stats.clear();
        call.run();
        return stats.getPrepareStatementCount();
    }
}
