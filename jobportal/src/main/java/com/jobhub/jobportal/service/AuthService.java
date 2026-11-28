package com.jobhub.jobportal.service;

import com.jobhub.jobportal.exception.ApiException;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight session handling (no JWT, no Spring Security).
 *
 * After a successful login the server issues a random opaque token and remembers
 * which user it belongs to. The client sends it as "Authorization: Bearer &lt;token&gt;".
 * The server then decides who the caller is and what they may do - the client can
 * no longer simply claim a user id.
 *
 * Limitations (documented in the README): tokens live in server memory, so all
 * users are logged out when the server restarts and this does not scale to
 * several server instances; the token is kept in browser localStorage (readable
 * by any script on the page) and travels over plain HTTP unless HTTPS is set up.
 * It is adequate for a college project, not a hardened production design.
 */
@Service
public class AuthService {

    private record Session(int userId, long expiresAtMillis) {
    }

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String BEARER = "Bearer ";

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final UserRepository userRepository;
    private final long ttlMillis;

    public AuthService(UserRepository userRepository,
                       @Value("${jobhub.auth.token-ttl-minutes:480}") long ttlMinutes) {
        this.userRepository = userRepository;
        this.ttlMillis = ttlMinutes * 60_000L;
    }

    public String issueToken(User user) {
        purgeExpired();
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new Session(user.getUserId(), System.currentTimeMillis() + ttlMillis));
        return token;
    }

    /** Returns the logged-in user or throws 401. */
    public User requireUser(String authorizationHeader) {
        String token = extractToken(authorizationHeader);
        Session session = sessions.get(token);
        if (session == null) {
            throw ApiException.unauthorized("Invalid or expired session. Please login again.");
        }
        if (System.currentTimeMillis() >= session.expiresAtMillis()) {
            sessions.remove(token);
            throw ApiException.unauthorized("Your session has expired. Please login again.");
        }
        return userRepository.findById(session.userId())
                .orElseThrow(() -> ApiException.unauthorized("Account no longer exists."));
    }

    /** Returns the logged-in user if they have the given role, otherwise 401 / 403. */
    public User requireRole(String authorizationHeader, String role) {
        User user = requireUser(authorizationHeader);
        if (user.getRole() == null || !user.getRole().equalsIgnoreCase(role)) {
            throw ApiException.forbidden("This action is only available to " + describe(role) + " accounts.");
        }
        return user;
    }

    public void logout(String authorizationHeader) {
        sessions.remove(extractToken(authorizationHeader));
    }

    private String extractToken(String header) {
        if (header == null || !header.regionMatches(true, 0, BEARER, 0, BEARER.length())
                || header.length() <= BEARER.length()) {
            throw ApiException.unauthorized("Please login to continue.");
        }
        return header.substring(BEARER.length()).trim();
    }

    private void purgeExpired() {
        long now = System.currentTimeMillis();
        sessions.values().removeIf(s -> now >= s.expiresAtMillis());
    }

    private static String describe(String role) {
        return "recruiter".equalsIgnoreCase(role) ? "recruiter" : "job seeker";
    }
}
