package com.vitconnect.user;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vitconnect.auth.AuthUser;
import com.vitconnect.common.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
@Tag(name = "Users", description = "Profiles, skills and people search")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/users/me")
    @Operation(summary = "Get my profile")
    public UserProfileResponse me(@AuthenticationPrincipal AuthUser me) {
        return userService.getProfile(me.id());
    }

    @PutMapping("/users/me")
    @Operation(summary = "Update my profile, including my skills")
    public UserProfileResponse updateMe(@AuthenticationPrincipal AuthUser me,
            @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(me.id(), request);
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "Get another student's profile")
    public UserProfileResponse getById(@PathVariable Long id) {
        return userService.getProfile(id);
    }

    @GetMapping("/users")
    @Operation(summary = "Search students across all VIT campuses by name, skill, campus, branch or year")
    public PageResponse<UserSummary> search(@AuthenticationPrincipal AuthUser me,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String skill,
            @RequestParam(required = false) Campus campus,
            @RequestParam(required = false) String branch,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return userService.search(me.id(), q, skill, campus, branch, year, page, size);
    }

    @GetMapping("/skills")
    @Operation(summary = "Skill autocomplete: names starting with the given prefix")
    public List<String> suggestSkills(@RequestParam(defaultValue = "") String prefix) {
        return userService.suggestSkills(prefix);
    }
}
