package com.jobhub.jobportal.service;

import com.jobhub.jobportal.exception.ApiException;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {

    @Mock
    UserRepository userRepository;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User("Rina", "rina@example.com", "hash", "recruiter");
        user.setUserId(5);
        when(userRepository.findById(5)).thenReturn(Optional.of(user));
    }

    @Test
    void issuedToken_identifiesTheUser() {
        AuthService auth = new AuthService(userRepository, 60);
        String token = auth.issueToken(user);

        assertEquals(user, auth.requireUser("Bearer " + token));
    }

    @Test
    void tokensAreUnique() {
        AuthService auth = new AuthService(userRepository, 60);
        assertNotEquals(auth.issueToken(user), auth.issueToken(user));
    }

    @Test
    void missingOrMalformedHeader_isUnauthorized() {
        AuthService auth = new AuthService(userRepository, 60);

        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ApiException.class, () -> auth.requireUser(null)).getStatus());
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ApiException.class, () -> auth.requireUser("Basic abc")).getStatus());
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ApiException.class, () -> auth.requireUser("Bearer ")).getStatus());
    }

    @Test
    void unknownToken_isUnauthorized() {
        AuthService auth = new AuthService(userRepository, 60);
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ApiException.class, () -> auth.requireUser("Bearer not-a-real-token")).getStatus());
    }

    @Test
    void expiredToken_isUnauthorized() {
        AuthService auth = new AuthService(userRepository, 0);
        String token = auth.issueToken(user);

        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ApiException.class, () -> auth.requireUser("Bearer " + token)).getStatus());
    }

    @Test
    void logout_invalidatesTheToken() {
        AuthService auth = new AuthService(userRepository, 60);
        String token = auth.issueToken(user);
        auth.logout("Bearer " + token);

        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ApiException.class, () -> auth.requireUser("Bearer " + token)).getStatus());
    }

    @Test
    void requireRole_wrongRole_isForbidden() {
        AuthService auth = new AuthService(userRepository, 60);
        String token = auth.issueToken(user);

        assertEquals(user, auth.requireRole("Bearer " + token, "recruiter"));
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ApiException.class, () -> auth.requireRole("Bearer " + token, "jobseeker")).getStatus());
    }
}
