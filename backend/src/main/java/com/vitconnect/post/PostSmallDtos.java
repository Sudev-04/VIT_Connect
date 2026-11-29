package com.vitconnect.post;

import jakarta.validation.constraints.NotNull;

/** Small request/response bodies and events for posts, kept together to avoid a file per two-line record. */
public final class PostSmallDtos {

    private PostSmallDtos() {
    }

    public record LikeResponse(boolean liked, int likeCount) {
    }

    public record UpdateTeamStatusRequest(@NotNull TeamStatus status) {
    }

    /** Published when a student likes a post for the first time (notifications listen for it on Day 3). */
    public record PostLikedEvent(Long postId, Long likerId, Long authorId) {
    }
}
