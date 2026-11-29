package com.vitconnect.post;

import java.time.Instant;
import java.util.List;

import com.vitconnect.user.AuthorSummary;
import com.vitconnect.user.Skill;

public record PostResponse(
        Long id,
        PostType type,
        AuthorSummary author,
        String content,
        String title,
        String eventName,
        Integer teamSizeNeeded,
        TeamStatus teamStatus,
        List<String> skills,
        int likeCount,
        int commentCount,
        boolean likedByMe,
        Instant createdAt) {

    static PostResponse from(Post p, boolean likedByMe) {
        return new PostResponse(p.getId(), p.getType(), AuthorSummary.from(p.getAuthor()), p.getContent(),
                p.getTitle(), p.getEventName(), p.getTeamSizeNeeded(), p.getTeamStatus(),
                p.getSkills().stream().map(Skill::getName).sorted().toList(),
                p.getLikeCount(), p.getCommentCount(), likedByMe, p.getCreatedAt());
    }
}
