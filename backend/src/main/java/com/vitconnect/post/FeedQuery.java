package com.vitconnect.post;

import java.util.Collection;

import com.vitconnect.user.Campus;

/**
 * Filters for the feed. Every field is optional; null means "don't filter on this".
 *
 * @param authorIds if set, only posts by these students (used for the "my connections" feed)
 * @param limit     page size (the repository fetches one extra row to know if there's a next page)
 */
public record FeedQuery(PostType type, Campus campus, String skill, Long authorId, Collection<Long> authorIds,
        TeamStatus teamStatus, FeedCursor before, int limit) {
}
