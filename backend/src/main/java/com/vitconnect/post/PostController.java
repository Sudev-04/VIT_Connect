package com.vitconnect.post;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vitconnect.auth.AuthUser;
import com.vitconnect.post.PostSmallDtos.LikeResponse;
import com.vitconnect.post.PostSmallDtos.UpdateTeamStatusRequest;
import com.vitconnect.user.Campus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/posts")
@Tag(name = "Posts", description = "Feed, team finder, likes")
public class PostController {

    private final PostService service;

    public PostController(PostService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "The feed, newest first. Filter by type, campus, skill, author or my connections; "
            + "page with ?before=<nextCursor>")
    public FeedResponse feed(@AuthenticationPrincipal AuthUser me,
            @RequestParam(required = false) PostType type,
            @RequestParam(required = false) Campus campus,
            @RequestParam(required = false) String skill,
            @RequestParam(required = false) Long authorId,
            @RequestParam(defaultValue = "false") boolean connectionsOnly,
            @RequestParam(required = false) TeamStatus teamStatus,
            @RequestParam(required = false) String before,
            @RequestParam(required = false) Integer limit) {
        return service.feed(me.id(), type, campus, skill, authorId, connectionsOnly, teamStatus, before, limit);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a post or a team request")
    public PostResponse create(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody CreatePostRequest request) {
        return service.create(me.id(), request);
    }

    @GetMapping("/{postId}")
    @Operation(summary = "Get one post")
    public PostResponse get(@AuthenticationPrincipal AuthUser me, @PathVariable Long postId) {
        return service.get(me.id(), postId);
    }

    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a post (your own, or any post if you are an admin)")
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long postId) {
        service.delete(me, postId);
    }

    @PatchMapping("/{postId}/team-status")
    @Operation(summary = "Open or close my team request")
    public PostResponse updateTeamStatus(@AuthenticationPrincipal AuthUser me, @PathVariable Long postId,
            @Valid @RequestBody UpdateTeamStatusRequest request) {
        return service.updateTeamStatus(me.id(), postId, request.status());
    }

    @PostMapping("/{postId}/like")
    @Operation(summary = "Like a post (liking twice is harmless)")
    public LikeResponse like(@AuthenticationPrincipal AuthUser me, @PathVariable Long postId) {
        return service.like(me.id(), postId);
    }

    @DeleteMapping("/{postId}/like")
    @Operation(summary = "Remove my like")
    public LikeResponse unlike(@AuthenticationPrincipal AuthUser me, @PathVariable Long postId) {
        return service.unlike(me.id(), postId);
    }
}
