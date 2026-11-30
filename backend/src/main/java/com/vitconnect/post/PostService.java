package com.vitconnect.post;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vitconnect.admin.AdminAction;
import com.vitconnect.admin.AuditLog;
import com.vitconnect.auth.AuthUser;
import com.vitconnect.common.error.ApiException;
import com.vitconnect.connection.ConnectionRepository;
import com.vitconnect.post.PostSmallDtos.LikeResponse;
import com.vitconnect.post.PostSmallDtos.PostLikedEvent;
import com.vitconnect.user.Campus;
import com.vitconnect.user.SkillService;
import com.vitconnect.user.UserRepository;

@Service
public class PostService {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 50;

    private final PostRepository posts;
    private final PostFeedRepository feedRepository;
    private final UserRepository users;
    private final ConnectionRepository connections;
    private final SkillService skillService;
    private final ApplicationEventPublisher events;
    private final AuditLog auditLog;

    public PostService(PostRepository posts, PostFeedRepository feedRepository, UserRepository users,
            ConnectionRepository connections, SkillService skillService, ApplicationEventPublisher events,
            AuditLog auditLog) {
        this.posts = posts;
        this.feedRepository = feedRepository;
        this.users = users;
        this.connections = connections;
        this.skillService = skillService;
        this.events = events;
        this.auditLog = auditLog;
    }

    @Transactional
    public PostResponse create(Long me, CreatePostRequest req) {
        Post post = new Post(users.getReferenceById(me), req.type(), req.content().trim());
        if (req.type() == PostType.TEAM_REQUEST) {
            if (isBlank(req.title()) || req.teamSizeNeeded() == null) {
                throw ApiException.badRequest("A team request needs a title and the number of people needed");
            }
            post.setTitle(req.title().trim());
            post.setEventName(isBlank(req.eventName()) ? null : req.eventName().trim());
            post.setTeamSizeNeeded(req.teamSizeNeeded());
            post.setTeamStatus(TeamStatus.OPEN);
        }
        post.setSkills(skillService.resolve(req.skills()));
        posts.save(post);
        return PostResponse.from(posts.findDetailedById(post.getId()).orElseThrow(), false);
    }

    @Transactional(readOnly = true)
    public PostResponse get(Long me, Long postId) {
        Post post = posts.findDetailedById(postId).orElseThrow(PostService::notFound);
        return PostResponse.from(post, !posts.findLikedPostIds(me, List.of(postId)).isEmpty());
    }

    /** One page of the feed, newest first. */
    @Transactional(readOnly = true)
    public FeedResponse feed(Long me, PostType type, Campus campus, String skill, Long authorId,
            boolean connectionsOnly, TeamStatus teamStatus, String before, Integer limit) {
        int size = limit == null ? DEFAULT_PAGE_SIZE : Math.clamp(limit, 1, MAX_PAGE_SIZE);
        List<Long> authorIds = null;
        if (connectionsOnly) {
            authorIds = new ArrayList<>(connections.findConnectedUserIds(me));
            authorIds.add(me); // my own posts appear in my connections feed too
        }
        FeedQuery q = new FeedQuery(type, campus, skill, authorId, authorIds, teamStatus,
                before == null || before.isBlank() ? null : FeedCursor.decode(before), size);

        List<Post> rows = feedRepository.find(q);
        boolean hasMore = rows.size() > size;
        List<Post> page = hasMore ? rows.subList(0, size) : rows;

        // One extra query for "did I like these?", instead of one per post.
        Set<Long> liked = page.isEmpty() ? Set.of()
                : new HashSet<>(posts.findLikedPostIds(me, page.stream().map(Post::getId).toList()));

        List<PostResponse> items = page.stream().map(p -> PostResponse.from(p, liked.contains(p.getId()))).toList();
        String nextCursor = hasMore ? FeedCursor.of(page.get(page.size() - 1)).encode() : null;
        return new FeedResponse(items, nextCursor);
    }

    /** Authors can delete their own posts; admins can delete any post (and that is audited). */
    @Transactional
    public void delete(AuthUser me, Long postId) {
        Post post = posts.findDetailedById(postId).orElseThrow(PostService::notFound);
        boolean isAuthor = post.getAuthor().getId().equals(me.id());
        if (!isAuthor && !me.isAdmin()) {
            throw ApiException.forbidden("You can only delete your own posts");
        }
        if (!isAuthor) {
            auditLog.record(me, AdminAction.Type.DELETE_POST, "POST", postId,
                    "Deleted a post by " + post.getAuthor().getFullName() + ": \"" + preview(post.getContent()) + "\"");
        }
        posts.delete(post); // likes, comments and skill links are removed by ON DELETE CASCADE
    }

    private static String preview(String text) {
        return text.length() <= 80 ? text : text.substring(0, 77) + "...";
    }

    @Transactional
    public PostResponse updateTeamStatus(Long me, Long postId, TeamStatus status) {
        Post post = posts.findDetailedById(postId).orElseThrow(PostService::notFound);
        requireAuthor(post, me, "Only the author can change this post");
        if (!post.isTeamRequest()) {
            throw ApiException.badRequest("Only team requests have a team status");
        }
        post.setTeamStatus(status);
        return PostResponse.from(post, !posts.findLikedPostIds(me, List.of(postId)).isEmpty());
    }

    @Transactional
    public LikeResponse like(Long me, Long postId) {
        Long authorId = posts.findById(postId).orElseThrow(PostService::notFound).getAuthor().getId();
        if (posts.insertLike(postId, me) == 1) {
            posts.adjustLikeCount(postId, 1);
            events.publishEvent(new PostLikedEvent(postId, me, authorId));
        }
        return new LikeResponse(true, posts.findLikeCount(postId));
    }

    @Transactional
    public LikeResponse unlike(Long me, Long postId) {
        if (!posts.existsById(postId)) {
            throw notFound();
        }
        if (posts.deleteLike(postId, me) == 1) {
            posts.adjustLikeCount(postId, -1);
        }
        return new LikeResponse(false, posts.findLikeCount(postId));
    }

    private static void requireAuthor(Post post, Long me, String message) {
        if (!post.getAuthor().getId().equals(me)) {
            throw ApiException.forbidden(message);
        }
    }

    static ApiException notFound() {
        return ApiException.notFound("Post not found");
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
