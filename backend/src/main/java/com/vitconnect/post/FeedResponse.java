package com.vitconnect.post;

import java.util.List;

/** One feed page. Pass nextCursor back as ?before= to get the next page; it is null on the last page. */
public record FeedResponse(List<PostResponse> items, String nextCursor) {
}
