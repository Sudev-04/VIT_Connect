package com.vitconnect.user;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    List<Skill> findByNameIn(Collection<String> names);

    /** For autocomplete: "re" -> react, redis, ... */
    List<Skill> findTop10ByNameStartingWithOrderByNameAsc(String prefix);

    /**
     * Creates the skill if it doesn't exist yet, atomically. Found by the load test: with a
     * "check, then insert" approach, two students adding the same new skill at the same moment
     * both inserted it and one got an error. ON CONFLICT DO NOTHING makes the second insert a no-op.
     */
    @Modifying
    @Query(value = "INSERT INTO skills (name) VALUES (:name) ON CONFLICT (name) DO NOTHING", nativeQuery = true)
    void insertIfMissing(@Param("name") String name);
}
