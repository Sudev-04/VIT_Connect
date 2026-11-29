package com.vitconnect.post;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

import com.vitconnect.user.Skill;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

/**
 * Builds the feed query from whichever filters are set. Written as plain JPQL (instead of
 * Spring Data method names) because the query changes shape with the filters and needs
 * keyset pagination, and so you can read exactly what runs.
 */
@Repository
public class PostFeedRepository {

    private final EntityManager em;

    public PostFeedRepository(EntityManager em) {
        this.em = em;
    }

    /** Returns up to {@code q.limit() + 1} posts, newest first, with each post's author already loaded. */
    public List<Post> find(FeedQuery q) {
        StringBuilder jpql = new StringBuilder("select p from Post p join fetch p.author a where 1 = 1");
        Map<String, Object> params = new HashMap<>();

        if (q.type() != null) {
            jpql.append(" and p.type = :type");
            params.put("type", q.type());
        }
        if (q.teamStatus() != null) {
            jpql.append(" and p.teamStatus = :teamStatus");
            params.put("teamStatus", q.teamStatus());
        }
        if (q.campus() != null) {
            jpql.append(" and a.campus = :campus");
            params.put("campus", q.campus());
        }
        if (q.authorId() != null) {
            jpql.append(" and a.id = :authorId");
            params.put("authorId", q.authorId());
        }
        if (q.skill() != null && !q.skill().isBlank()) {
            jpql.append(" and exists (select 1 from Post p2 join p2.skills s where p2 = p and s.name = :skill)");
            params.put("skill", Skill.normalize(q.skill()));
        }
        if (q.authorIds() != null) {
            // "My connections" feed. The ids are looked up first (see PostService) because an IN-list lets
            // PostgreSQL use idx_posts_author_created; sub-queries here made it scan the whole feed index
            // (measured: 179 ms vs 0.6 ms on 200k posts, see docs/query-optimisation.md).
            jpql.append(" and a.id in :authorIds");
            params.put("authorIds", q.authorIds());
        }
        if (q.before() != null) {
            // Keyset condition as a row comparison: "(createdAt, id) is older than the cursor".
            // Measured 1 ms, vs 15 ms for the equivalent "a < x or (a = x and b < y)" form,
            // because PostgreSQL can start the index scan exactly at the cursor.
            jpql.append(" and (p.createdAt, p.id) < (:cursorTime, :cursorId)");
            params.put("cursorTime", q.before().createdAt());
            params.put("cursorId", q.before().id());
        }
        jpql.append(" order by p.createdAt desc, p.id desc");

        TypedQuery<Post> query = em.createQuery(jpql.toString(), Post.class);
        params.forEach(query::setParameter);
        query.setMaxResults(q.limit() + 1);
        List<Post> posts = query.getResultList();
        loadSkills(posts);
        return posts;
    }

    /**
     * Loads the skills of every post on the page in ONE query. Skills aren't join-fetched in the main
     * query because "join fetch" of a collection plus a row limit makes Hibernate page in memory.
     * Relying on batch fetching alone wasn't safe either: QueryCountTest showed the later native
     * "liked by me" query clears Hibernate's batch queue, which silently brought back one query per post.
     */
    private void loadSkills(List<Post> posts) {
        if (!posts.isEmpty()) {
            em.createQuery("select p from Post p left join fetch p.skills where p in :posts", Post.class)
                    .setParameter("posts", posts)
                    .getResultList();
        }
    }
}
