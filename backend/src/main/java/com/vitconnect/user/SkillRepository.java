package com.vitconnect.user;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    List<Skill> findByNameIn(Collection<String> names);

    /** For autocomplete: "re" -> react, redis, ... */
    List<Skill> findTop10ByNameStartingWithOrderByNameAsc(String prefix);
}
