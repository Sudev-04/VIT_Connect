package com.vitconnect.admin;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vitconnect.admin.AdminDtos.AdminActionResponse;
import com.vitconnect.admin.AdminDtos.AdminUserRow;
import com.vitconnect.admin.AdminDtos.StatsResponse;
import com.vitconnect.auth.AuthUser;
import com.vitconnect.common.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Admin-only endpoints. SecurityConfig restricts /api/admin/** to ROLE_ADMIN, so a student's token gets 403
 * before any of this code runs. Admins delete individual posts and comments through the normal
 * DELETE /api/posts/{id} and DELETE /api/comments/{id} endpoints.
 */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin")
public class AdminController {

    private final AdminService service;

    public AdminController(AdminService service) {
        this.service = service;
    }

    @GetMapping("/stats")
    @Operation(summary = "Platform totals and users per campus")
    public StatsResponse stats() {
        return service.stats();
    }

    @GetMapping("/users")
    @Operation(summary = "All accounts, newest first; search by name or email")
    public PageResponse<AdminUserRow> users(@RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean bannedOnly,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.users(q, bannedOnly, page, size);
    }

    @PostMapping("/users/{userId}/ban")
    @Operation(summary = "Ban an account (logs them out and blocks login)")
    public AdminUserRow ban(@AuthenticationPrincipal AuthUser me, @PathVariable Long userId) {
        return service.ban(me, userId);
    }

    @PostMapping("/users/{userId}/unban")
    @Operation(summary = "Lift a ban")
    public AdminUserRow unban(@AuthenticationPrincipal AuthUser me, @PathVariable Long userId) {
        return service.unban(me, userId);
    }

    @DeleteMapping("/users/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Permanently delete an account and everything it posted")
    public void deleteUser(@AuthenticationPrincipal AuthUser me, @PathVariable Long userId) {
        service.deleteUser(me, userId);
    }

    @GetMapping("/actions")
    @Operation(summary = "Audit log of admin actions, newest first")
    public PageResponse<AdminActionResponse> actions(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.actions(page, size);
    }
}
