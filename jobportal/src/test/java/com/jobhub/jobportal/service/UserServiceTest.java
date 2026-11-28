package com.jobhub.jobportal.service;

import com.jobhub.jobportal.dto.AuthResponse;
import com.jobhub.jobportal.dto.LoginRequest;
import com.jobhub.jobportal.dto.RegisterRequest;
import com.jobhub.jobportal.exception.ApiException;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.repository.ApplicationRepository;
import com.jobhub.jobportal.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserServiceTest {

    @Mock
    UserRepository userRepository;
    @Mock
    ApplicationRepository applicationRepository;
    @Mock
    AuthService authService;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, applicationRepository, encoder, authService, true);
    }

    private User userWithHash(int id, String rawPassword, String role) {
        User user = new User("Test User", "test@example.com", encoder.encode(rawPassword), role);
        user.setUserId(id);
        return user;
    }

    @Test
    void register_hashesPasswordAndNormalisesEmailAndRole() {
        when(userRepository.existsByEmailIgnoreCase("asha@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        service.register(new RegisterRequest("Asha", "ASHA@Example.com", "secret1", "JobSeeker"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User saved = captor.getValue();
        assertEquals("asha@example.com", saved.getEmail());
        assertEquals("jobseeker", saved.getRole());
        assertNotEquals("secret1", saved.getPassword());
        assertTrue(saved.getPassword().startsWith("$2"));
        assertTrue(encoder.matches("secret1", saved.getPassword()));
    }

    @Test
    void register_duplicateEmail_isConflict() {
        when(userRepository.existsByEmailIgnoreCase("dup@example.com")).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.register(new RegisterRequest("Dup", "dup@example.com", "secret1", "recruiter")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void register_invalidRole_isBadRequest() {
        ApiException ex = assertThrows(ApiException.class,
                () -> service.register(new RegisterRequest("X", "x@example.com", "secret1", "admin")));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void login_success_returnsTokenAndNoPassword() {
        User user = userWithHash(7, "secret1", "jobseeker");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));
        when(authService.issueToken(user)).thenReturn("tok123");

        AuthResponse response = service.login(new LoginRequest("test@example.com", "secret1", "jobseeker"));

        assertEquals(7, response.userId());
        assertEquals("tok123", response.token());
        assertEquals("jobseeker", response.role());
    }

    @Test
    void login_wrongPassword_isUnauthorized() {
        User user = userWithHash(7, "secret1", "jobseeker");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("test@example.com", "wrong", null)));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
    }

    @Test
    void login_unknownEmail_isUnauthorized() {
        when(userRepository.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("nobody@example.com", "secret1", null)));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
    }

    @Test
    void login_roleMismatch_isForbidden() {
        User user = userWithHash(7, "secret1", "jobseeker");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("test@example.com", "secret1", "recruiter")));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void login_legacyPlainTextPassword_isUpgradedToBcrypt() {
        User legacy = new User("Old", "test@example.com", "plain123", "jobseeker");
        legacy.setUserId(3);
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(legacy));
        when(authService.issueToken(legacy)).thenReturn("tok");

        service.login(new LoginRequest("test@example.com", "plain123", "jobseeker"));

        verify(userRepository).save(legacy);
        assertTrue(legacy.getPassword().startsWith("$2"));
        assertTrue(encoder.matches("plain123", legacy.getPassword()));
    }

    @Test
    void login_legacyPlainTextPassword_rejectedWhenUpgradeDisabled() {
        UserService strict = new UserService(userRepository, applicationRepository, encoder, authService, false);
        User legacy = new User("Old", "test@example.com", "plain123", "jobseeker");
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(legacy));

        ApiException ex = assertThrows(ApiException.class,
                () -> strict.login(new LoginRequest("test@example.com", "plain123", null)));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
    }

    @Test
    void getProfile_ownProfile_isAllowed() {
        User me = userWithHash(1, "secret1", "jobseeker");
        when(userRepository.findById(1)).thenReturn(Optional.of(me));

        assertEquals(me, service.getProfile(me, 1));
    }

    @Test
    void getProfile_someoneElse_isForbidden() {
        User me = userWithHash(1, "secret1", "jobseeker");
        User other = userWithHash(2, "secret1", "jobseeker");
        when(userRepository.findById(2)).thenReturn(Optional.of(other));

        ApiException ex = assertThrows(ApiException.class, () -> service.getProfile(me, 2));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void getProfile_recruiterCanViewTheirApplicant() {
        User recruiter = userWithHash(10, "secret1", "recruiter");
        User applicant = userWithHash(2, "secret1", "jobseeker");
        when(userRepository.findById(2)).thenReturn(Optional.of(applicant));
        when(applicationRepository.existsByJob_Recruiter_UserIdAndApplicant_UserId(10, 2)).thenReturn(true);

        assertEquals(applicant, service.getProfile(recruiter, 2));
    }

    @Test
    void getProfile_missingUser_isNotFound() {
        User me = userWithHash(1, "secret1", "jobseeker");
        when(userRepository.findById(99)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> service.getProfile(me, 99));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }
}
