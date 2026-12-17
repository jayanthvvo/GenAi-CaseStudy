package com.example.demo.controller;

import com.example.demo.dto.request.EmailOnlyRequest;
import com.example.demo.dto.request.LoginRequest;
import com.example.demo.dto.request.RefreshTokenRequest;
import com.example.demo.dto.request.RegisterRequest;
import com.example.demo.dto.request.ResetPasswordRequest;
import com.example.demo.dto.request.UpdateProfileRequest;
import com.example.demo.dto.request.VerifyEmailRequest;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.AuthResponse;
import com.example.demo.dto.response.UserDto;
import com.example.demo.security.UserPrincipal;
import com.example.demo.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Endpoints for user registration, JWT login, token refresh, and profile")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new Resident account and email a 6-digit verification code")
    public ResponseEntity<ApiResponse<UserDto>> register(@Valid @RequestBody RegisterRequest request) {
        UserDto userDto = authService.register(request);
        return new ResponseEntity<>(
                ApiResponse.created("Verification code sent to " + userDto.getEmail() + ". Please verify your email to activate your account.", userDto),
                HttpStatus.CREATED);
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify resident email address with the 6-digit code sent during registration")
    public ResponseEntity<ApiResponse<UserDto>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        UserDto userDto = authService.verifyRegistrationEmail(request);
        return ResponseEntity.ok(ApiResponse.ok("Email verified successfully. You can now sign in.", userDto));
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Resend the 6-digit email verification code for an unverified account")
    public ResponseEntity<ApiResponse<Void>> resendVerification(@Valid @RequestBody EmailOnlyRequest request) {
        authService.resendRegistrationCode(request);
        return ResponseEntity.ok(ApiResponse.ok("If an unverified account exists for that email, a new verification code has been sent.", null));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Send a 6-digit password reset verification code to the registered email")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody EmailOnlyRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.ok("If an account exists with that email, a 6-digit password reset code has been sent.", null));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Verify the 6-digit reset code and update the account password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.ok("Password reset successfully. Please sign in with your new password.", null));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with email and password to receive JWT tokens")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh-token")
    @Operation(summary = "Rotate refresh token and obtain a fresh access token")
    public ResponseEntity<AuthResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        AuthResponse response = authService.refreshToken(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/me")
    @Operation(summary = "Get the authenticated user's profile")
    public ResponseEntity<ApiResponse<UserDto>> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new com.example.demo.exception.UnauthorizedException("Authentication required to fetch profile");
        }
        UserDto profile = authService.getProfile(principal.getId());
        return ResponseEntity.ok(ApiResponse.ok(profile));
    }

    @PutMapping("/me")
    @Operation(summary = "Update the authenticated user's profile")
    public ResponseEntity<ApiResponse<UserDto>> updateCurrentUser(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        if (principal == null) {
            throw new com.example.demo.exception.UnauthorizedException("Authentication required to update profile");
        }
        UserDto updated = authService.updateProfile(
                principal.getId(),
                request.getFullName(),
                request.getPhoneNumber(),
                request.getCurrentPassword(),
                request.getNewPassword()
        );
        return ResponseEntity.ok(ApiResponse.ok("Profile updated successfully", updated));
    }
}
