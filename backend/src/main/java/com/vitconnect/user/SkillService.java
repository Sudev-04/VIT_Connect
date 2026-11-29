package com.vitconnect.user;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Turns skill names typed by users into Skill rows, shared by profiles and posts. */
@Service
public class SkillService {

    private final SkillRepository skills;

    public SkillService(SkillRepository skills) {
        this.skills = skills;
    }

    /**
     * Normalises the names, creates any that don't exist yet (safely, even if other requests are
     * creating the same skill at the same moment), then loads them all.
     */
    @Transactional
    public Set<Skill> resolve(List<String> rawNames) {
        if (rawNames == null || rawNames.isEmpty()) {
            return new HashSet<>();
        }
        Set<String> names = rawNames.stream().map(Skill::normalize).filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> existing = skills.findByNameIn(names).stream().map(Skill::getName).collect(Collectors.toSet());
        names.stream().filter(n -> !existing.contains(n)).forEach(skills::insertIfMissing);
        return new HashSet<>(skills.findByNameIn(names));
    }

    @Transactional(readOnly = true)
    public List<String> suggest(String prefix) {
        String p = Skill.normalize(prefix == null ? "" : prefix);
        return skills.findTop10ByNameStartingWithOrderByNameAsc(p).stream().map(Skill::getName).toList();
    }
}
