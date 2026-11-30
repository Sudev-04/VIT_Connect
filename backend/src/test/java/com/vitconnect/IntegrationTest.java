package com.vitconnect;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vitconnect.user.Campus;

/**
 * Shared setup for API tests: a real Spring context, real security and a real PostgreSQL database.
 * Every test runs in a transaction that is rolled back at the end, so tests never affect each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class IntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    /** A signed-up test student and their JWT. */
    protected record Student(Long id, String name, String token) {
    }

    /** Signs up a new student on the given campus with a unique, valid email for that campus. */
    protected Student student(String name, Campus campus) throws Exception {
        String email = name.toLowerCase(Locale.ROOT).replace(' ', '.') + SEQ.incrementAndGet() + "@"
                + campus.emailDomain();
        return register(email, name, campus);
    }

    /** Signs up with an exact email (password "password123"). */
    protected Student register(String email, String name, Campus campus) throws Exception {
        String body = json.writeValueAsString(Map.of(
                "email", email, "password", "password123", "fullName", name, "campus", campus.name()));
        JsonNode res = read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()));
        return new Student(res.at("/user/id").asLong(), name, res.get("token").asText());
    }

    /** Signs up the admin listed in app.admin-emails (application-test.yml). */
    protected Student admin() throws Exception {
        return register("test.admin@vitapstudent.ac.in", "Test Admin", Campus.AP);
    }

    protected Student student(String name) throws Exception {
        return student(name, Campus.AP);
    }

    protected ResultActions get(String path, Student as) throws Exception {
        return mvc.perform(auth(MockMvcRequestBuilders.get(path), as));
    }

    protected ResultActions postJson(String path, Student as, Object body) throws Exception {
        MockHttpServletRequestBuilder req = auth(post(path), as);
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON)
                    .content(body instanceof String s ? s : json.writeValueAsString(body));
        }
        return mvc.perform(req);
    }

    protected ResultActions patchJson(String path, Student as, Object body) throws Exception {
        return mvc.perform(auth(patch(path), as).contentType(MediaType.APPLICATION_JSON)
                .content(body instanceof String s ? s : json.writeValueAsString(body)));
    }

    protected ResultActions deleteAs(String path, Student as) throws Exception {
        return mvc.perform(auth(delete(path), as));
    }

    protected JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, Student as) {
        return as == null ? req : req.header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token());
    }
}
