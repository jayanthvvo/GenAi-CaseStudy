package com.example.demo.service;

import com.example.demo.dto.request.CreateStaffRequest;
import com.example.demo.dto.request.EmailOnlyRequest;
import com.example.demo.dto.request.LoginRequest;
import com.example.demo.dto.request.RefreshTokenRequest;
import com.example.demo.dto.request.RegisterRequest;
import com.example.demo.dto.request.ResetPasswordRequest;
import com.example.demo.dto.request.VerifyEmailRequest;
import com.example.demo.dto.response.AuthResponse;
import com.example.demo.dto.response.UserDto;
import com.example.demo.exception.BadRequestException;
import com.example.demo.exception.DuplicateResourceException;
import com.example.demo.exception.ForbiddenException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.exception.UnauthorizedException;
import com.example.demo.model.Department;
import com.example.demo.model.RefreshToken;
import com.example.demo.model.Role;
import com.example.demo.model.User;
import com.example.demo.model.UserStatus;
import com.example.demo.model.VerificationPurpose;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.RefreshTokenRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.JwtTokenProvider;
import com.example.demo.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final VerificationCodeService verificationCodeService;
    private final long refreshTokenExpirationMs;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            DepartmentRepository departmentRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtTokenProvider tokenProvider,
            VerificationCodeService verificationCodeService,
            @Value("${app.jwt.refresh-token-expiration-ms:604800000}") long refreshTokenExpirationMs) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokenProvider = tokenProvider;
        this.verificationCodeService = verificationCodeService;
        this.refreshTokenExpirationMs = refreshTokenExpirationMs;
    }

    @Transactional
    public UserDto createStaffUser(CreateStaffRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account with email " + email + " already exists");
        }

        Department department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + request.getDepartmentId()));

        User user = new User(
                email,
                passwordEncoder.encode(request.getPassword()),
                request.getFullName().trim(),
                request.getPhoneNumber(),
                Role.ROLE_STAFF
        );
        user.setUsername(deriveUniqueUsername(null, email));
        user.setDepartment(department);

        User savedUser = userRepository.save(user);
        return UserDto.from(savedUser);
    }

    @Transactional
    public UserDto register(RegisterRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        User existingByEmail = userRepository.findByEmail(email).orElse(null);
        if (existingByEmail != null && !Boolean.FALSE.equals(existingByEmail.getEmailVerified())) {
            throw new DuplicateResourceException("User already exists: An account with email '" + email + "' is already registered. Please sign in instead.");
        }

        String username = request.getUsername();
        if (username != null && !username.isBlank()) {
            username = username.toLowerCase().trim();
            User existingByUsername = userRepository.findByUsername(username).orElse(null);
            if (existingByUsername != null && (existingByEmail == null || !existingByUsername.getId().equals(existingByEmail.getId()))) {
                throw new DuplicateResourceException("User already exists: Username '" + username + "' is already taken. Please choose another or sign in.");
            }
        } else if (existingByEmail != null && existingByEmail.getUsername() != null && !existingByEmail.getUsername().isBlank()) {
            username = existingByEmail.getUsername();
        } else {
            username = deriveUniqueUsername(null, email);
        }

        User user = existingByEmail != null
                ? existingByEmail
                : new User(email, passwordEncoder.encode(request.getPassword()), request.getFullName().trim(), request.getPhoneNumber(), Role.ROLE_RESIDENT);

        user.setFullName(request.getFullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setPhoneNumber(request.getPhoneNumber());
        user.setUsername(username);
        user.setRole(Role.ROLE_RESIDENT);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(false);

        User savedUser = userRepository.save(user);
        verificationCodeService.issueAndSendRegistrationCode(savedUser.getEmail(), savedUser.getFullName(), false);
        return UserDto.from(savedUser);
    }

    @Transactional
    public UserDto verifyRegistrationEmail(VerifyEmailRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("No registration found for this email address."));

        if (!Boolean.FALSE.equals(user.getEmailVerified())) {
            throw new BadRequestException("This email address is already verified. Please sign in.");
        }

        verificationCodeService.verifyAndConsume(email, VerificationPurpose.REGISTRATION, request.getCode());
        user.setEmailVerified(true);
        User savedUser = userRepository.save(user);
        return UserDto.from(savedUser);
    }

    @Transactional
    public void resendRegistrationCode(EmailOnlyRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        userRepository.findByEmail(email).ifPresent(user -> {
            if (Boolean.FALSE.equals(user.getEmailVerified()) && user.getStatus() == UserStatus.ACTIVE) {
                verificationCodeService.issueAndSendRegistrationCode(user.getEmail(), user.getFullName(), true);
            }
        });
    }

    @Transactional
    public void forgotPassword(EmailOnlyRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        userRepository.findByEmail(email).ifPresent(user -> {
            if (user.getStatus() == UserStatus.ACTIVE) {
                verificationCodeService.issueAndSendPasswordResetCode(user.getEmail(), user.getFullName());
            }
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        verificationCodeService.verifyAndConsume(email, VerificationPurpose.PASSWORD_RESET, request.getCode());

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Invalid or expired verification code."));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("Your account is suspended or inactive");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword().trim()));
        user.setEmailVerified(true);
        userRepository.save(user);

        // Invalidate any previously issued refresh tokens on password reset
        refreshTokenRepository.deleteByUserId(user.getId());
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail().toLowerCase().trim(),
                        request.getPassword()
                )
        );

        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();

        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (Boolean.FALSE.equals(user.getEmailVerified())) {
            SecurityContextHolder.clearContext();
            throw new ForbiddenException("Email address not verified. Please enter the 6-digit verification code sent to your inbox before signing in.");
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String accessToken = tokenProvider.generateToken(userPrincipal);
        IssuedRefreshToken issued = issueRefreshToken(user);

        return new AuthResponse(
                accessToken,
                issued.rawToken(),
                tokenProvider.getExpirationInSeconds(),
                UserDto.from(user)
        );
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        String rawRefreshToken = request.getRefreshToken() != null ? request.getRefreshToken().trim() : "";
        String tokenDigest = sha256Hex(rawRefreshToken);

        RefreshToken storedToken = refreshTokenRepository.findByTokenHash(tokenDigest)
                .or(() -> refreshTokenRepository.findByTokenHash(rawRefreshToken))
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (Boolean.TRUE.equals(storedToken.getRevoked())) {
            refreshTokenRepository.deleteByUserId(storedToken.getUser().getId());
            throw new UnauthorizedException("Refresh token was revoked due to reuse detection");
        }

        if (storedToken.getExpiryDate().isBefore(Instant.now())) {
            refreshTokenRepository.delete(storedToken);
            throw new UnauthorizedException("Refresh token expired. Please log in again.");
        }

        User user = storedToken.getUser();
        if (user.getStatus() != UserStatus.ACTIVE) {
            refreshTokenRepository.deleteByUserId(user.getId());
            throw new UnauthorizedException("User account is suspended or inactive");
        }
        if (Boolean.FALSE.equals(user.getEmailVerified())) {
            refreshTokenRepository.deleteByUserId(user.getId());
            throw new UnauthorizedException("Email address is not verified");
        }

        UserPrincipal userPrincipal = UserPrincipal.create(user);

        // Rotate token
        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);

        IssuedRefreshToken newRefresh = issueRefreshToken(user);
        String newAccessToken = tokenProvider.generateToken(userPrincipal);

        return new AuthResponse(
                newAccessToken,
                newRefresh.rawToken(),
                tokenProvider.getExpirationInSeconds(),
                UserDto.from(user)
        );
    }

    private record IssuedRefreshToken(RefreshToken entity, String rawToken) {}

    private IssuedRefreshToken issueRefreshToken(User user) {
        String rawToken = UUID.randomUUID().toString();
        RefreshToken token = new RefreshToken(
                user,
                sha256Hex(rawToken),
                Instant.now().plusMillis(refreshTokenExpirationMs)
        );
        return new IssuedRefreshToken(refreshTokenRepository.save(token), rawToken);
    }

    private String deriveUniqueUsername(String explicitUsername, String email) {
        String base = explicitUsername;
        if ((base == null || base.isBlank()) && email != null && email.contains("@")) {
            base = email.substring(0, email.indexOf('@'));
        }
        if (base == null || base.isBlank()) {
            base = "user";
        }
        String clean = base.toLowerCase().trim();
        if (!Boolean.TRUE.equals(userRepository.existsByUsername(clean))) {
            return clean;
        }
        int suffix = 1;
        while (Boolean.TRUE.equals(userRepository.existsByUsername(clean + suffix))) {
            suffix++;
        }
        return clean + suffix;
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encoded);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    @Transactional(readOnly = true)
    public UserDto getProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        return UserDto.from(user);
    }

    @Transactional
    public UserDto updateProfile(Long userId, String fullName, String phoneNumber, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (fullName != null && !fullName.isBlank()) {
            user.setFullName(fullName.trim());
        }
        if (phoneNumber != null) {
            user.setPhoneNumber(phoneNumber.trim());
        }

        if (newPassword != null && !newPassword.isBlank()) {
            if (currentPassword == null || currentPassword.isBlank()) {
                throw new BadRequestException("Current password is required to update password");
            }
            if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
                throw new BadRequestException("Current password does not match");
            }
            if (newPassword.trim().length() < 6) {
                throw new BadRequestException("New password must be at least 6 characters");
            }
            user.setPasswordHash(passwordEncoder.encode(newPassword.trim()));
        }

        return UserDto.from(userRepository.save(user));
    }

    @Transactional
    public UserDto updateProfile(Long userId, String fullName, String phoneNumber) {
        return updateProfile(userId, fullName, phoneNumber, null, null);
    }
}
