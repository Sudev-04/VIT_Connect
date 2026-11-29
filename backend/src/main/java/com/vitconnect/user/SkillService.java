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

    /** Re-uses skills that already exist and creates only the new ones (names are normalised first). */
    @Transactional
    public Set<Skill> resolve(List<String> rawNames) {
        if (rawNames == null || rawNames.isEmpty()) {
            return new HashSet<>();
        }
        Set<String> names = rawNames.stream().map(Skill::normalize).filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Skill> result = new HashSet<>(skills.findByNameIn(names));
        Set<String> existing = result.stream().map(Skill::getName).collect(Collectors.toSet());
        names.stream()
                .filter(n -> !existing.contains(n))
                .map(n -> skills.save(new Skill(n)))
                .forEach(result::add);
        return result;
    }

    @Transactional(readOnly = true)
    public List<String> suggest(String prefix) {
        String p = Skill.normalize(prefix == null ? "" : prefix);
        return skills.findTop10ByNameStartingWithOrderByNameAsc(p).stream().map(Skill::getName).toList();
    }
}
