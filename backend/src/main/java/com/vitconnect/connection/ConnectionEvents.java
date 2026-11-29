package com.vitconnect.connection;

/**
 * Events published after connection changes. The notification module (Day 3) listens for them,
 * so this module never has to know that notifications exist.
 */
public final class ConnectionEvents {

    private ConnectionEvents() {
    }

    public record Requested(Long connectionId, Long fromUserId, Long toUserId) {
    }

    public record Accepted(Long connectionId, Long requesterId, Long accepterId) {
    }
}
