package com.vitconnect.connection;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vitconnect.auth.AuthUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/connections")
@Tag(name = "Connections", description = "Connect with other students")
public class ConnectionController {

    private final ConnectionService service;

    public ConnectionController(ConnectionService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "My connections")
    public List<ConnectionResponse> myConnections(@AuthenticationPrincipal AuthUser me) {
        return service.myConnections(me.id());
    }

    @GetMapping("/requests")
    @Operation(summary = "Requests other students sent me")
    public List<ConnectionResponse> incoming(@AuthenticationPrincipal AuthUser me) {
        return service.incomingRequests(me.id());
    }

    @GetMapping("/requests/sent")
    @Operation(summary = "Requests I sent that are still pending")
    public List<ConnectionResponse> sent(@AuthenticationPrincipal AuthUser me) {
        return service.sentRequests(me.id());
    }

    @GetMapping("/status/{userId}")
    @Operation(summary = "My connection status with a student (decides which button the profile shows)")
    public ConnectionStatusResponse status(@AuthenticationPrincipal AuthUser me, @PathVariable Long userId) {
        return service.statusWith(me.id(), userId);
    }

    @PostMapping("/users/{userId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Send a connection request (accepts theirs if they already sent me one)")
    public ConnectionResponse send(@AuthenticationPrincipal AuthUser me, @PathVariable Long userId) {
        return service.sendRequest(me.id(), userId);
    }

    @PostMapping("/{connectionId}/accept")
    @Operation(summary = "Accept a request sent to me")
    public ConnectionResponse accept(@AuthenticationPrincipal AuthUser me, @PathVariable Long connectionId) {
        return service.accept(me.id(), connectionId);
    }

    @DeleteMapping("/{connectionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Decline, cancel, or remove a connection")
    public void remove(@AuthenticationPrincipal AuthUser me, @PathVariable Long connectionId) {
        service.remove(me.id(), connectionId);
    }
}
