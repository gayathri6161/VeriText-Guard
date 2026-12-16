package com.veritextguard.service;

import com.veritextguard.dto.LoginRequest;
import com.veritextguard.dto.RegisterRequest;
import com.veritextguard.dto.RegisterResponse;
import com.veritextguard.dto.UserProfileResponse;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.RoleEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.exception.ApiException;
import com.veritextguard.repository.RoleRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityContextRepository securityContextRepository;
    private final AuditService auditService;

    @Value("${server.servlet.session.cookie.name:VTG_SESSION}")
    private String sessionCookieName;

    @Value("${server.servlet.session.cookie.secure:false}")
    private boolean sessionCookieSecure;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            SecurityContextRepository securityContextRepository,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.securityContextRepository = securityContextRepository;
        this.auditService = auditService;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request, HttpServletRequest httpRequest) {
        RoleName requestedRole = parseSelfRegistrationRole(request.requestedRole());
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String cleanFullName = request.fullName().trim();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ERR_EMAIL_EXISTS",
                    "An account with this email address already exists."
            );
        }

        RoleEntity role = roleRepository.findByRoleName(requestedRole)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "ERR_ROLE_NOT_SEEDED",
                        "Requested system role is not initialized."
                ));

        AccountStatus initialStatus = requestedRole == RoleName.ROLE_FACULTY
                ? AccountStatus.PENDING_APPROVAL
                : AccountStatus.ACTIVE;

        Instant now = Instant.now();
        UserEntity user = new UserEntity(
                UUID.randomUUID(),
                normalizedEmail,
                cleanFullName,
                passwordEncoder.encode(request.password()),
                role.roleId(),
                role.roleName(),
                initialStatus,
                now,
                now
        );

        userRepository.save(user);

        String actionType = requestedRole == RoleName.ROLE_FACULTY
                ? "FACULTY_REGISTRATION_PENDING"
                : "USER_REGISTERED";
        auditService.recordEvent(
                user.userId(),
                role.roleName().name(),
                actionType,
                "User",
                user.userId(),
                "SUCCESS",
                httpRequest,
                "Registered user with status " + initialStatus.name()
        );

        String message = requestedRole == RoleName.ROLE_FACULTY
                ? "Faculty registration submitted and is pending administrator approval."
                : "Registration successful. You may now log in.";

        return new RegisterResponse(
                user.userId(),
                user.email(),
                user.fullName(),
                user.roleName().name(),
                user.accountStatus().name(),
                message
        );
    }

    public UserProfileResponse login(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        UserEntity user = userRepository.findByEmail(normalizedEmail).orElse(null);

        if (user == null || !passwordEncoder.matches(request.password(), user.passwordHash())) {
            auditService.recordEvent(
                    user != null ? user.userId() : null,
                    user != null ? user.roleName().name() : "ANONYMOUS",
                    "LOGIN_FAILED",
                    "User",
                    user != null ? user.userId() : null,
                    "FAILURE",
                    httpRequest,
                    "Invalid login credentials"
            );
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "ERR_INVALID_CREDENTIALS",
                    "Invalid email or password."
            );
        }

        if (user.accountStatus() != AccountStatus.ACTIVE) {
            auditService.recordEvent(
                    user.userId(),
                    user.roleName().name(),
                    "LOGIN_DENIED",
                    "User",
                    user.userId(),
                    "DENIED",
                    httpRequest,
                    "Login blocked for account status " + user.accountStatus().name()
            );
            throw switch (user.accountStatus()) {
                case PENDING_APPROVAL -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "ERR_ACCOUNT_PENDING_APPROVAL",
                        "Your faculty account is pending administrator approval."
                );
                case REJECTED -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "ERR_ACCOUNT_REJECTED",
                        "Your faculty registration request was rejected."
                );
                case DEACTIVATED -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "ERR_ACCOUNT_DEACTIVATED",
                        "Your account has been deactivated."
                );
                default -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "ERR_ACCOUNT_INACTIVE",
                        "Account is not active."
                );
            };
        }

        VeriTextUserPrincipal principal = new VeriTextUserPrincipal(user);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.getAuthorities()
        );

        HttpSession session = httpRequest.getSession(true);
        if (!session.isNew()) {
            httpRequest.changeSessionId();
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        auditService.recordEvent(
                user.userId(),
                user.roleName().name(),
                "LOGIN_SUCCESS",
                "User",
                user.userId(),
                "SUCCESS",
                httpRequest,
                "User authenticated via HttpOnly session"
        );

        return toProfileResponse(user);
    }

    public void logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse, VeriTextUserPrincipal principal) {
        UUID actorId = principal != null ? principal.getUserId() : null;
        String actorRole = principal != null ? principal.getRoleName().name() : "ANONYMOUS";

        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();

        Cookie expiredCookie = new Cookie(sessionCookieName, "");
        expiredCookie.setPath("/");
        expiredCookie.setHttpOnly(true);
        expiredCookie.setSecure(sessionCookieSecure);
        expiredCookie.setMaxAge(0);
        expiredCookie.setAttribute("SameSite", "Lax");
        httpResponse.addCookie(expiredCookie);

        auditService.recordEvent(
                actorId,
                actorRole,
                "LOGOUT",
                "User",
                actorId,
                "SUCCESS",
                httpRequest,
                "User session invalidated"
        );
    }

    public UserProfileResponse getCurrentUser(VeriTextUserPrincipal principal) {
        if (principal == null) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "ERR_UNAUTHORIZED",
                    "Authentication is required to access this resource."
            );
        }
        UserEntity user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "ERR_UNAUTHORIZED",
                        "Authenticated user account no longer exists."
                ));
        if (user.accountStatus() != AccountStatus.ACTIVE) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ACCOUNT_INACTIVE",
                    "Authenticated account is no longer active."
            );
        }
        return toProfileResponse(user);
    }

    private RoleName parseSelfRegistrationRole(String rawRole) {
        RoleName role;
        try {
            role = RoleName.valueOf(rawRole.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_ROLE",
                    "Requested role must be ROLE_STUDENT or ROLE_FACULTY."
            );
        }

        if (role == RoleName.ROLE_ADMIN) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR_ROLE_NOT_ALLOWED",
                    "Administrator accounts cannot be self-registered."
            );
        }
        return role;
    }

    public static UserProfileResponse toProfileResponse(UserEntity user) {
        return new UserProfileResponse(
                user.userId(),
                user.email(),
                user.fullName(),
                user.roleName().name(),
                user.accountStatus().name(),
                user.createdAt()
        );
    }
}
