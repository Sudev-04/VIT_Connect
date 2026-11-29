package com.vitconnect;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.vitconnect.user.Campus;

class ConnectionIntegrationTest extends IntegrationTest {

    @Test
    void sendThenAcceptRequest() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar", Campus.VELLORE); // connections work across campuses

        long id = read(postJson("/api/connections/users/" + ravi.id(), asha, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.user.fullName").value("Ravi Kumar"))).get("id").asLong();

        get("/api/connections/requests", ravi).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].user.fullName").value("Asha Rao"));
        get("/api/connections/requests/sent", asha).andExpect(jsonPath("$", hasSize(1)));
        get("/api/connections/status/" + ravi.id(), asha).andExpect(jsonPath("$.state").value("REQUEST_SENT"));
        get("/api/connections/status/" + asha.id(), ravi).andExpect(jsonPath("$.state").value("REQUEST_RECEIVED"));

        postJson("/api/connections/" + id + "/accept", ravi, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.user.fullName").value("Asha Rao"))
                .andExpect(jsonPath("$.connectedAt").isNotEmpty());

        get("/api/connections", asha).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].user.fullName").value("Ravi Kumar"));
        get("/api/connections", ravi).andExpect(jsonPath("$[0].user.fullName").value("Asha Rao"));
        get("/api/connections/requests", ravi).andExpect(jsonPath("$", hasSize(0)));
        get("/api/connections/status/" + ravi.id(), asha).andExpect(jsonPath("$.state").value("CONNECTED"));
    }

    @Test
    void cannotConnectWithYourselfOrUnknownUser() throws Exception {
        Student asha = student("Asha Rao");
        postJson("/api/connections/users/" + asha.id(), asha, null).andExpect(status().isBadRequest());
        postJson("/api/connections/users/999999", asha, null).andExpect(status().isNotFound());
        get("/api/connections/status/" + asha.id(), asha).andExpect(jsonPath("$.state").value("SELF"));
    }

    @Test
    void duplicateRequestsAreConflicts() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        long id = read(postJson("/api/connections/users/" + ravi.id(), asha, null)).get("id").asLong();

        postJson("/api/connections/users/" + ravi.id(), asha, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Connection request already sent"));

        postJson("/api/connections/" + id + "/accept", ravi, null).andExpect(status().isOk());
        postJson("/api/connections/users/" + ravi.id(), asha, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You are already connected"));
    }

    @Test
    void requestingBackAcceptsTheExistingRequest() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        postJson("/api/connections/users/" + ravi.id(), asha, null).andExpect(status().isCreated());

        postJson("/api/connections/users/" + asha.id(), ravi, null)
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        get("/api/connections", asha).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void onlyTheReceiverCanAccept() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        long id = read(postJson("/api/connections/users/" + ravi.id(), asha, null)).get("id").asLong();

        postJson("/api/connections/" + id + "/accept", asha, null).andExpect(status().isForbidden());
    }

    @Test
    void strangersCantSeeOrTouchOthersConnections() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        Student meera = student("Meera Iyer");
        long id = read(postJson("/api/connections/users/" + ravi.id(), asha, null)).get("id").asLong();

        deleteAs("/api/connections/" + id, meera).andExpect(status().isNotFound());
        postJson("/api/connections/" + id + "/accept", meera, null).andExpect(status().isNotFound());
    }

    @Test
    void decliningDeletesTheRequestSoItCanBeSentAgain() throws Exception {
        Student asha = student("Asha Rao");
        Student ravi = student("Ravi Kumar");
        long id = read(postJson("/api/connections/users/" + ravi.id(), asha, null)).get("id").asLong();

        deleteAs("/api/connections/" + id, ravi).andExpect(status().isNoContent());
        get("/api/connections/status/" + ravi.id(), asha).andExpect(jsonPath("$.state").value("NONE"));
        postJson("/api/connections/users/" + ravi.id(), asha, null).andExpect(status().isCreated());
    }
}
