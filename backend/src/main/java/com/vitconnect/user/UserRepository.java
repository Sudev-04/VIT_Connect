package com.vitconnect.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data writes the SQL for these methods from their names and annotations. */
public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Loads the user and their skills in ONE query (a join), instead of a second query for skills. */
    @EntityGraph(attributePaths = "skills")
    @Query("select u from User u where u.id = :id")
    Optional<User> findWithSkillsById(@Param("id") Long id);

    @Query("select u.id from User u where u.bannedAt is not null")
    List<Long> findBannedIds();
}
