package com.vitconnect.connection;

import java.util.List;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vitconnect.common.error.ApiException;
import com.vitconnect.connection.ConnectionStatusResponse.State;
import com.vitconnect.user.User;
import com.vitconnect.user.UserRepository;

@Service
public class ConnectionService {

    private final ConnectionRepository connections;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public ConnectionService(ConnectionRepository connections, UserRepository users,
            ApplicationEventPublisher events) {
        this.connections = connections;
        this.users = users;
        this.events = events;
    }

    /**
     * Send a request to {@code targetId}. If they already sent ME a request,
     * this simply accepts theirs instead of creating a second one.
     */
    @Transactional
    public ConnectionResponse sendRequest(Long me, Long targetId) {
        if (me.equals(targetId)) {
            throw ApiException.badRequest("You can't connect with yourself");
        }
        User target = users.findById(targetId).orElseThrow(() -> ApiException.notFound("User not found"));

        Optional<Connection> existing = connections.findBetween(me, targetId);
        if (existing.isPresent()) {
            Connection c = existing.get();
            if (c.getStatus() == ConnectionStatus.PENDING && c.getAddressee().getId().equals(me)) {
                return acceptRequest(c, me);
            }
            throw ApiException.conflict(c.getStatus() == ConnectionStatus.ACCEPTED
                    ? "You are already connected"
                    : "Connection request already sent");
        }

        Connection c = connections.save(new Connection(users.getReferenceById(me), target));
        events.publishEvent(new ConnectionEvents.Requested(c.getId(), me, targetId));
        return ConnectionResponse.of(c, target);
    }

    @Transactional
    public ConnectionResponse accept(Long me, Long connectionId) {
        Connection c = load(me, connectionId);
        if (!c.getAddressee().getId().equals(me)) {
            throw ApiException.forbidden("Only the person who received the request can accept it");
        }
        if (c.getStatus() == ConnectionStatus.ACCEPTED) {
            throw ApiException.conflict("You are already connected");
        }
        return acceptRequest(c, me);
    }

    /** Decline (receiver), cancel (sender) or remove (either side, once connected). */
    @Transactional
    public void remove(Long me, Long connectionId) {
        connections.delete(load(me, connectionId));
    }

    @Transactional(readOnly = true)
    public List<ConnectionResponse> myConnections(Long me) {
        return connections.findAccepted(me).stream()
                .map(c -> ConnectionResponse.of(c, c.otherThan(me)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ConnectionResponse> incomingRequests(Long me) {
        return connections.findIncomingPending(me).stream()
                .map(c -> ConnectionResponse.of(c, c.getRequester()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ConnectionResponse> sentRequests(Long me) {
        return connections.findOutgoingPending(me).stream()
                .map(c -> ConnectionResponse.of(c, c.getAddressee()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ConnectionStatusResponse statusWith(Long me, Long otherId) {
        if (me.equals(otherId)) {
            return new ConnectionStatusResponse(State.SELF, null);
        }
        return connections.findBetween(me, otherId)
                .map(c -> new ConnectionStatusResponse(stateFor(c, me), c.getId()))
                .orElse(new ConnectionStatusResponse(State.NONE, null));
    }

    private ConnectionResponse acceptRequest(Connection c, Long me) {
        c.accept(); // saved automatically when the transaction commits
        events.publishEvent(new ConnectionEvents.Accepted(c.getId(), c.getRequester().getId(), me));
        return ConnectionResponse.of(c, c.getRequester());
    }

    /** Someone else's connection is reported as "not found", so ids can't be used to snoop on other students. */
    private Connection load(Long me, Long connectionId) {
        return connections.findById(connectionId)
                .filter(c -> c.involves(me))
                .orElseThrow(() -> ApiException.notFound("Connection not found"));
    }

    private static State stateFor(Connection c, Long me) {
        if (c.getStatus() == ConnectionStatus.ACCEPTED) {
            return State.CONNECTED;
        }
        return c.getRequester().getId().equals(me) ? State.REQUEST_SENT : State.REQUEST_RECEIVED;
    }
}
