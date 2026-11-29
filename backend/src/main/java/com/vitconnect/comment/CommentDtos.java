package com.vitconnect.comment;

import java.time.Instant;

import com.vitconnect.user.AuthorSummary;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class CommentDtos {

    private CommentDtos() {
    }

    public record CreateCommentRequest(@NotBlank @Size(max = 1000) String content) {
    }

    public record CommentResponse(Long id, Long postId, AuthorSummary author, String content, Instant createdAt) {

        static CommentResponse from(Comment c) {
            return new CommentResponse(c.getId(), c.getPost().getId(), AuthorSummary.from(c.getAuthor()),
                    c.getContent(), c.getCreatedAt());
        }
    }

    /** Published after a comment is added (notifications listen for it on Day 3). */
    public record PostCommentedEvent(Long postId, Long commentId, Long commenterId, Long postAuthorId) {
    }
}
