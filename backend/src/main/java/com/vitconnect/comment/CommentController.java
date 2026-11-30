package com.vitconnect.comment;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vitconnect.auth.AuthUser;
import com.vitconnect.comment.CommentDtos.CommentResponse;
import com.vitconnect.comment.CommentDtos.CreateCommentRequest;
import com.vitconnect.common.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
@Tag(name = "Comments", description = "Comments on posts")
public class CommentController {

    private final CommentService service;

    public CommentController(CommentService service) {
        this.service = service;
    }

    @GetMapping("/posts/{postId}/comments")
    @Operation(summary = "Comments on a post, oldest first")
    public PageResponse<CommentResponse> list(@PathVariable Long postId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(postId, page, size);
    }

    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Comment on a post")
    public CommentResponse add(@AuthenticationPrincipal AuthUser me, @PathVariable Long postId,
            @Valid @RequestBody CreateCommentRequest request) {
        return service.add(me.id(), postId, request.content());
    }

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a comment (yours, any comment on your post, or any comment if you are an admin)")
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long commentId) {
        service.delete(me, commentId);
    }
}
