package com.vitconnect.connection;

/**
 * What the profile screen needs to decide which button to show:
 * NONE ("Connect"), REQUEST_SENT ("Pending"), REQUEST_RECEIVED ("Accept"), CONNECTED ("Message"), SELF.
 */
public record ConnectionStatusResponse(State state, Long connectionId) {

    public enum State { NONE, REQUEST_SENT, REQUEST_RECEIVED, CONNECTED, SELF }
}
