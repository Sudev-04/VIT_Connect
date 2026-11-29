package com.vitconnect.comment;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vitconnect.comment.CommentDtos.CommentResponse;
import com.vitconnect.comment.CommentDtos.PostCommentedEvent;
import com.vitconnect.common.PageResponse;
import com.vitconnect.common.error.ApiException;
import com.vitconnect.post.Post;
import com.vitconnect.post.PostRepository;
import com.vitconnect.user.UserRepository;

@Service
public class CommentService {

    private static final int MAX_PAGE_SIZE = 50;

    private final CommentRepository comments;
    private final PostRepository posts;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public CommentService(CommentRepository comments, PostRepository posts, UserRepository users,
            ApplicationEventPublisher events) {
        this.comments = comments;
        this.posts = posts;
        this.users = users;
        this.events = events;
    }

    @Transactional
    public CommentResponse add(Long me, Long postId, String content) {
        Post post = posts.findById(postId).orElseThrow(() -> ApiException.notFound("Post not found"));
        Long postAuthorId = post.getAuthor().getId();
        Comment comment = comments.save(new Comment(post, users.getReferenceById(me), content.trim()));
        CommentResponse response = CommentResponse.from(comment); // build before the counter update clears the session
        posts.adjustCommentCount(postId, 1);
        events.publishEvent(new PostCommentedEvent(postId, comment.getId(), me, postAuthorId));
        return response;
    }

    @Transactional(readOnly = true)
    public PageResponse<CommentResponse> list(Long postId, int page, int size) {
        if (!posts.existsById(postId)) {
            throw ApiException.notFound("Post not found");
        }
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by("createdAt").and(Sort.by("id")));
        return PageResponse.from(comments.findByPost(postId, pageable), CommentResponse::from);
    }

    /** The comment's author can delete it, and so can the author of the post it's on. */
    @Transactional
    public void delete(Long me, Long commentId) {
        Comment comment = comments.findById(commentId)
                .orElseThrow(() -> ApiException.notFound("Comment not found"));
        Long postId = comment.getPost().getId();
        boolean isCommentAuthor = comment.getAuthor().getId().equals(me);
        boolean isPostAuthor = comment.getPost().getAuthor().getId().equals(me);
        if (!isCommentAuthor && !isPostAuthor) {
            throw ApiException.forbidden("You can only delete your own comments");
        }
        comments.delete(comment);
        posts.adjustCommentCount(postId, -1);
    }
}
