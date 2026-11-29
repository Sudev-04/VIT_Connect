package com.vitconnect.post;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, Long> {

    @EntityGraph(attributePaths = {"author", "skills"})
    @Query("select p from Post p where p.id = :id")
    Optional<Post> findDetailedById(@Param("id") Long id);

    /**
     * Records a like. ON CONFLICT DO NOTHING makes it idempotent: a second like by the same
     * student inserts nothing and returns 0, so the counter below is only bumped once.
     */
    @Modifying
    @Query(value = "INSERT INTO post_likes (post_id, user_id) VALUES (:postId, :userId) ON CONFLICT DO NOTHING",
            nativeQuery = true)
    int insertLike(@Param("postId") Long postId, @Param("userId") Long userId);

    @Modifying
    @Query(value = "DELETE FROM post_likes WHERE post_id = :postId AND user_id = :userId", nativeQuery = true)
    int deleteLike(@Param("postId") Long postId, @Param("userId") Long userId);

    /** Atomic increment in the database: two students liking at the same instant both count. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Post p set p.likeCount = p.likeCount + :delta where p.id = :postId")
    int adjustLikeCount(@Param("postId") Long postId, @Param("delta") int delta);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Post p set p.commentCount = p.commentCount + :delta where p.id = :postId")
    int adjustCommentCount(@Param("postId") Long postId, @Param("delta") int delta);

    @Query("select p.likeCount from Post p where p.id = :postId")
    int findLikeCount(@Param("postId") Long postId);

    /** Which of these posts has this student liked? One query for a whole feed page. */
    @Query(value = "SELECT post_id FROM post_likes WHERE user_id = :userId AND post_id IN (:postIds)",
            nativeQuery = true)
    List<Long> findLikedPostIds(@Param("userId") Long userId, @Param("postIds") Collection<Long> postIds);
}
