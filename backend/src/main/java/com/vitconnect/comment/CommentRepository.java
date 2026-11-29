package com.vitconnect.comment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    /**
     * Comments on a post, oldest first, with authors loaded in the same query.
     * The separate countQuery is needed because "join fetch" can't be used in a COUNT.
     */
    @Query(value = "select c from Comment c join fetch c.author where c.post.id = :postId",
            countQuery = "select count(c) from Comment c where c.post.id = :postId")
    Page<Comment> findByPost(@Param("postId") Long postId, Pageable pageable);
}
