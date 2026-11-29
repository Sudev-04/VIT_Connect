package com.vitconnect.connection;

import java.time.Instant;

import com.vitconnect.user.User;
import com.vitconnect.user.UserSummary;

/** A connection as seen by one student: "user" is always the OTHER person. */
public record ConnectionResponse(Long id, UserSummary user, ConnectionStatus status, Instant requestedAt,
        Instant connectedAt) {

    static ConnectionResponse of(Connection c, User other) {
        return new ConnectionResponse(c.getId(), UserSummary.from(other), c.getStatus(), c.getCreatedAt(),
                c.getRespondedAt());
    }
}
