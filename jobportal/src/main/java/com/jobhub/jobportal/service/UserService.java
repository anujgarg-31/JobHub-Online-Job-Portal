package com.jobhub.jobportal.service;

import com.jobhub.jobportal.dto.AuthResponse;
import com.jobhub.jobportal.dto.LoginRequest;
import com.jobhub.jobportal.dto.RegisterRequest;
import com.jobhub.jobportal.exception.ApiException;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.repository.ApplicationRepository;
import com.jobhub.jobportal.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class UserService {

    public static final String JOBSEEKER = "jobseeker";
    public static final String RECRUITER = "recruiter";

    private static final Pattern BCRYPT_HASH = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$.{53}$");

    private final UserRepository userRepository;
    private final ApplicationRepository applicationRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final boolean legacyPlaintextUpgrade;

    public UserService(UserRepository userRepository,
                       ApplicationRepository applicationRepository,
                       PasswordEncoder passwordEncoder,
                       AuthService authService,
                       @Value("${jobhub.auth.legacy-plaintext-upgrade:true}") boolean legacyPlaintextUpgrade) {
        this.userRepository = userRepository;
        this.applicationRepository = applicationRepository;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
        this.legacyPlaintextUpgrade = legacyPlaintextUpgrade;
    }

    @Transactional
    public User register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists.");
        }
        User user = new User(
                request.name().trim(),
                email,
                passwordEncoder.encode(request.password()),
                normalizeRole(request.role()));
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("An account with this email already exists.");
        }
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password."));

        if (!passwordMatches(user, request.password())) {
            throw ApiException.unauthorized("Invalid email or password.");
        }
        if (request.role() != null && !request.role().isBlank()
                && !normalizeRole(request.role()).equalsIgnoreCase(user.getRole())) {
            throw ApiException.forbidden("This account is registered as a "
                    + (RECRUITER.equalsIgnoreCase(user.getRole()) ? "Recruiter" : "Job Seeker")
                    + ". Please choose the correct role.");
        }
        String token = authService.issueToken(user);
        return new AuthResponse(user.getUserId(), user.getName(), user.getEmail(), user.getRole(), token);
    }

    @Transactional(readOnly = true)
    public User getProfile(User requester, int id) {
        User target = userRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("User not found."));
        boolean self = requester.getUserId() == id;
        boolean recruiterOfApplicant = RECRUITER.equalsIgnoreCase(requester.getRole())
                && applicationRepository.existsByJob_Recruiter_UserIdAndApplicant_UserId(
                requester.getUserId(), id);
        if (!self && !recruiterOfApplicant) {
            throw ApiException.forbidden("You are not allowed to view this profile.");
        }
        return target;
    }

    /**
     * BCrypt check. Accounts created before Review 2 still hold a plain-text password;
     * if that is the case (and the upgrade is enabled) a correct password is accepted
     * once and immediately replaced by its BCrypt hash.
     */
    private boolean passwordMatches(User user, String rawPassword) {
        String stored = user.getPassword();
        if (stored == null) {
            return false;
        }
        if (BCRYPT_HASH.matcher(stored).matches()) {
            return passwordEncoder.matches(rawPassword, stored);
        }
        if (legacyPlaintextUpgrade && MessageDigest.isEqual(
                stored.getBytes(StandardCharsets.UTF_8), rawPassword.getBytes(StandardCharsets.UTF_8))) {
            user.setPassword(passwordEncoder.encode(rawPassword));
            userRepository.save(user);
            return true;
        }
        return false;
    }

    static String normalizeRole(String role) {
        String normalized = role == null ? "" : role.trim().toLowerCase(Locale.ROOT);
        if (!JOBSEEKER.equals(normalized) && !RECRUITER.equals(normalized)) {
            throw ApiException.badRequest("Role must be jobseeker or recruiter.");
        }
        return normalized;
    }
}
