package com.jobhub.jobportal.dto;

/** Login response: the same user fields as before plus a session token. Never contains the password. */
public record AuthResponse(int userId, String name, String email, String role, String token) {
}
