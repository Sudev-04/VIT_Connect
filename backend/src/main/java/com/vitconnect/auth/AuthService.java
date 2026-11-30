package com.vitconnect.auth;

import java.util.List;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vitconnect.common.config.AppProperties;
import com.vitconnect.common.error.ApiException;
import com.vitconnect.user.Campus;
import com.vitconnect.user.Role;
import com.vitconnect.user.User;
import com.vitconnect.user.UserProfileResponse;
import com.vitconnect.user.UserRepository;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AppProperties props;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
            AppProperties props) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.props = props;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = normalizeEmail(req.email());
        checkCampusEmail(email, req.campus());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName().trim());
        user.setCampus(req.campus());
        user.setBranch(req.branch() == null || req.branch().isBlank() ? null : req.branch().trim());
        user.setGraduationYear(req.graduationYear());
        user.setRole(props.adminEmailSet().contains(email) ? Role.ADMIN : Role.STUDENT);
        users.save(user);
        return tokenFor(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmail(normalizeEmail(req.email()))
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                // Same message for "no such user" and "wrong password", so attackers can't probe which emails exist.
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        // Checked only after the password, so the ban status isn't revealed to someone guessing.
        if (user.isBanned()) {
            throw ApiException.forbidden("This account has been suspended by an admin");
        }
        return tokenFor(user);
    }

    /** Only VIT student emails can sign up, and the domain must match the chosen campus. */
    private static void checkCampusEmail(String email, Campus campus) {
        String domain = email.substring(email.indexOf('@') + 1);
        List<Campus> campusesForDomain = Campus.forDomain(domain);
        if (campusesForDomain.isEmpty()) {
            throw ApiException.badRequest("Use your VIT student email");
        }
        if (!campusesForDomain.contains(campus)) {
            throw ApiException.badRequest("@" + domain + " is not a " + campus.displayName() + " student email");
        }
    }

    private AuthResponse tokenFor(User user) {
        String token = jwtService.generateToken(user.getId(), user.getEmail(), user.getRole());
        return new AuthResponse(token, "Bearer", jwtService.expirationSeconds(), UserProfileResponse.from(user));
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
