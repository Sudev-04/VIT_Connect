package com.vitconnect.post;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import com.vitconnect.common.error.ApiException;

/**
 * Keyset ("cursor") pagination for the feed. Instead of "skip the first 400 posts" (OFFSET 400),
 * the app sends back the position of the last post it saw, and the next page is
 * "posts older than that". The database can jump straight there using an index,
 * so page 50 is as fast as page 1, and new posts arriving don't shift or duplicate items.
 *
 * The cursor is the last post's (createdAt, id), encoded as an opaque string.
 * The id breaks ties when two posts share the same timestamp.
 */
public record FeedCursor(Instant createdAt, Long id) {

    public static FeedCursor of(Post post) {
        return new FeedCursor(post.getCreatedAt(), post.getId());
    }

    public String encode() {
        String raw = createdAt + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static FeedCursor decode(String cursor) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            int bar = raw.indexOf('|');
            return new FeedCursor(Instant.parse(raw.substring(0, bar)), Long.valueOf(raw.substring(bar + 1)));
        } catch (RuntimeException ex) {
            throw ApiException.badRequest("Invalid cursor");
        }
    }
}
