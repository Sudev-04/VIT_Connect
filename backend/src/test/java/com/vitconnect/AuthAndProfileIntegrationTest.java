package com.vitconnect;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Calls the real API (controllers, security, database) the way the app would.
 * Each test runs in a transaction that is rolled back afterwards, so tests don't affect each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthAndProfileIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Test
    void campusesArePublic() throws Exception {
        mvc.perform(get("/api/auth/campuses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[2].code").value("AP"))
                .andExpect(jsonPath("$[2].emailDomain").value("vitapstudent.ac.in"));
    }

    @Test
    void registerRejectsNonVitEmail() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("someone@gmail.com", "Some One", "AP")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Use your VIT student email"));
    }

    @Test
    void registerRejectsEmailFromAnotherCampus() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("asha.22bce1000@vitapstudent.ac.in", "Asha Rao", "VELLORE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("@vitapstudent.ac.in is not a VIT Vellore student email"));
    }

    @Test
    void velloreAndChennaiShareADomain() throws Exception {
        register("meera.2023@vitstudent.ac.in", "Meera Iyer", "VELLORE");
        register("karthik.2023@vitstudent.ac.in", "Karthik S", "CHENNAI");
    }

    @Test
    void registerValidatesFields() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"not-an-email\",\"password\":\"short\",\"fullName\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.campus").exists());
    }

    @Test
    void registerThenLoginReturnsToken() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("Asha.22BCE1001@VITAPstudent.ac.in", "Asha Rao", "AP")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("asha.22bce1001@vitapstudent.ac.in"))
                .andExpect(jsonPath("$.user.campus").value("AP"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"asha.22bce1001@vitapstudent.ac.in\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        register("dup.22bce1002@vitapstudent.ac.in", "Dup One", "AP");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("dup.22bce1002@vitapstudent.ac.in", "Dup Two", "AP")))
                .andExpect(status().isConflict());
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        register("ravi.22bce1003@vitapstudent.ac.in", "Ravi Kumar", "AP");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ravi.22bce1003@vitapstudent.ac.in\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void protectedEndpointNeedsToken() throws Exception {
        mvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer not.a.real.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateProfileNormalisesSkillsAndSearchWorksAcrossCampuses() throws Exception {
        String asha = register("asha.22bce1004@vitapstudent.ac.in", "Asha Rao", "AP");
        String meera = register("meera.22bce1005@vitbhopal.ac.in", "Meera Iyer", "BHOPAL");
        String ravi = register("ravi.2024@vitstudent.ac.in", "Ravi Kumar", "VELLORE");

        String skills = """
                {"fullName":"%s","skills":["  React  ","SPRING   boot","react"]}
                """;
        mvc.perform(put("/api/users/me").header("Authorization", "Bearer " + asha)
                .contentType(MediaType.APPLICATION_JSON).content(skills.formatted("Asha Rao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills", contains("react", "spring boot")));
        mvc.perform(put("/api/users/me").header("Authorization", "Bearer " + meera)
                .contentType(MediaType.APPLICATION_JSON).content(skills.formatted("Meera Iyer")))
                .andExpect(status().isOk());

        // Ravi (Vellore) finds React developers on every campus...
        mvc.perform(get("/api/users").param("skill", "React").header("Authorization", "Bearer " + ravi))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].fullName").value("Asha Rao"))
                .andExpect(jsonPath("$.content[1].fullName").value("Meera Iyer"));

        // ...or only on one campus.
        mvc.perform(get("/api/users").param("skill", "spring boot").param("campus", "BHOPAL")
                .header("Authorization", "Bearer " + ravi))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].campus").value("BHOPAL"));

        mvc.perform(get("/api/skills").param("prefix", "re").header("Authorization", "Bearer " + ravi))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("react"));
    }

    @Test
    void unknownUserIsNotFound() throws Exception {
        String token = register("x.22bce1006@vitapstudent.ac.in", "X Y", "AP");
        mvc.perform(get("/api/users/999999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User not found"));
    }

    private String register(String email, String name, String campus) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody(email, name, campus)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(body);
        return node.get("token").asText();
    }

    private static String registerBody(String email, String name, String campus) {
        return "{\"email\":\"" + email + "\",\"password\":\"password123\",\"fullName\":\"" + name
                + "\",\"campus\":\"" + campus + "\"}";
    }
}
