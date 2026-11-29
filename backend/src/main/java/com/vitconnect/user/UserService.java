package com.vitconnect.user;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vitconnect.common.PageResponse;
import com.vitconnect.common.error.ApiException;

@Service
public class UserService {

    private static final int MAX_PAGE_SIZE = 50;

    private final UserRepository users;
    private final SkillRepository skills;

    public UserService(UserRepository users, SkillRepository skills) {
        this.users = users;
        this.skills = skills;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long userId) {
        return UserProfileResponse.from(loadWithSkills(userId));
    }

    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest req) {
        User user = loadWithSkills(userId);
        user.setFullName(req.fullName().trim());
        user.setBranch(blankToNull(req.branch()));
        user.setGraduationYear(req.graduationYear());
        user.setBio(blankToNull(req.bio()));
        user.setGithubUrl(blankToNull(req.githubUrl()));
        user.setLinkedinUrl(blankToNull(req.linkedinUrl()));
        if (req.skills() != null) {
            user.setSkills(resolveSkills(req.skills()));
        }
        // No save() call needed: the entity is "managed" inside this transaction,
        // so Hibernate writes the changes when the transaction commits.
        return UserProfileResponse.from(user);
    }

    @Transactional(readOnly = true)
    public PageResponse<UserSummary> search(Long currentUserId, String q, String skill, Campus campus,
            String branch, Integer year, int page, int size) {
        Specification<User> spec = Specification.allOf(
                UserSpecifications.notUser(currentUserId),
                UserSpecifications.nameContains(q),
                UserSpecifications.hasSkill(skill),
                UserSpecifications.onCampus(campus),
                UserSpecifications.branchEquals(branch),
                UserSpecifications.graduatesIn(year));
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by("fullName").and(Sort.by("id")));
        return PageResponse.from(users.findAll(spec, pageable), UserSummary::from);
    }

    @Transactional(readOnly = true)
    public List<String> suggestSkills(String prefix) {
        String p = Skill.normalize(prefix == null ? "" : prefix);
        return skills.findTop10ByNameStartingWithOrderByNameAsc(p).stream().map(Skill::getName).toList();
    }

    User loadWithSkills(Long userId) {
        return users.findWithSkillsById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
    }

    /** Re-use skills that already exist; create only the new ones. */
    private Set<Skill> resolveSkills(List<String> rawNames) {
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

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
