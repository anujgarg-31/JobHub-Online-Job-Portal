package com.jobhub.jobportal.controller;

import com.jobhub.jobportal.dto.AuthResponse;
import com.jobhub.jobportal.dto.LoginRequest;
import com.jobhub.jobportal.dto.RegisterRequest;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.service.AuthService;
import com.jobhub.jobportal.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final AuthService authService;

    public UserController(UserService userService, AuthService authService) {
        this.userService = userService;
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public User register(@Valid @RequestBody RegisterRequest request) {
        return userService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
    }

    /** Profile of the logged-in user. */
    @GetMapping("/me")
    public User me(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return authService.requireUser(authorization);
    }

    @GetMapping("/{id}")
    public User getUserById(@PathVariable int id,
                            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return userService.getProfile(authService.requireUser(authorization), id);
    }
}
