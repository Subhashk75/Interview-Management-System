package com.ims.backend.modules.auth.controller;

import com.ims.backend.common.ApiResponse;
import com.ims.backend.modules.auth.dto.*;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication & Account Security", description = "Endpoints for JWT login, candidate registration, token refresh, password resets, and user session")
public class AuthController {

    private final AuthService authService;

    @Value("${app.jwt.refresh-cookie-name:ims_refresh_token}")
    private String refreshCookieName;

    @Value("${app.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    @Value("${app.jwt.refresh-cookie-secure:false}")
    private boolean refreshCookieSecure;

    @Value("${app.jwt.refresh-cookie-same-site:Lax}")
    private String refreshCookieSameSite;

    @PostMapping("/login")
    @Operation(summary = "User Login", description = "Authenticates user credentials and returns JWT access and refresh tokens")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return withRefreshCookie(ApiResponse.success("Login successful", response), response.getRefreshToken(), response.isRememberMe());
    }

    @PostMapping({"/signup", "/register-candidate"})
    @Operation(summary = "Candidate Registration", description = "Public endpoint that can only register candidate accounts")
    public ResponseEntity<ApiResponse<UserDto>> signup(@Valid @RequestBody CandidateRegisterRequest request) {
        UserDto userDto = authService.registerCandidate(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Candidate account registered successfully", userDto));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request Password Reset", description = "Sends a password reset link when an eligible account exists")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest servletRequest
    ) {
        authService.forgotPassword(request.getEmail(), servletRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.message(
                "If an account exists for that email, password reset instructions will be sent."
        ));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset Password", description = "Validates a one-time reset token and updates the password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.message("Password reset successfully. Please sign in."));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh JWT Token", description = "Exchanges a valid refresh token for a newly signed access token")
    public ResponseEntity<ApiResponse<LoginResponse>> refreshToken(
            @CookieValue(name = "${app.jwt.refresh-cookie-name:ims_refresh_token}", required = false) String refreshToken
    ) {
        if (refreshToken == null) {
            throw new com.ims.backend.exception.UnauthorizedException("Refresh token is missing");
        }
        LoginResponse response = authService.refreshToken(refreshToken);
        return withRefreshCookie(ApiResponse.success("Token refreshed successfully", response), response.getRefreshToken(), response.isRememberMe());
    }

    @PostMapping("/change-password")
    @Operation(summary = "Mandatory / Self Change Password", description = "Changes password for current user and clears requiresPasswordChange flag")
    public ResponseEntity<ApiResponse<LoginResponse>> changePassword(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        LoginResponse response = authService.changePassword(principal.getId(), request);
        return withRefreshCookie(
                ApiResponse.success("Password changed successfully", response),
                response.getRefreshToken(),
                response.isRememberMe()
        );
    }

    @GetMapping("/me")
    @Operation(summary = "Get Current User Profile", description = "Returns active user identity, assigned role, and permissions")
    public ResponseEntity<ApiResponse<UserDto>> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        UserDto userDto = authService.getCurrentUser(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("User profile retrieved successfully", userDto));
    }

    @PostMapping("/logout")
    @Operation(summary = "User Logout", description = "Stateless logout confirmation")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = "${app.jwt.refresh-cookie-name:ims_refresh_token}", required = false) String refreshToken
    ) {
        authService.logout(refreshToken);
        ResponseCookie cookie = buildRefreshCookie(null, 0);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.message("Logged out successfully"));
    }

    private ResponseEntity<ApiResponse<LoginResponse>> withRefreshCookie(
            ApiResponse<LoginResponse> body,
            String refreshToken,
            boolean rememberMe
    ) {
        ResponseCookie cookie = buildRefreshCookie(refreshToken, rememberMe ? refreshExpirationMs / 1000 : -1);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(body);
    }

    private ResponseCookie buildRefreshCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(refreshCookieName, value == null ? "" : value)
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite(refreshCookieSameSite)
                .path("/api/v1/auth")
                .maxAge(maxAgeSeconds)
                .build();
    }
}
