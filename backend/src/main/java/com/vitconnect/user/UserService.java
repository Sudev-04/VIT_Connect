package com.vitconnect.user;

import java.util.List;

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
    private final SkillService skillService;

    public UserService(UserRepository users, SkillService skillService) {
        this.users = users;
        this.skillService = skillService;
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
            user.setSkills(skillService.resolve(req.skills()));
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
                UserSpecifications.notBanned(),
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
        return skillService.suggest(prefix);
    }

    User loadWithSkills(Long userId) {
        return users.findWithSkillsById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
