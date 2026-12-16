package com.veritextguard;

import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.RoleEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.repository.AuditEventRepository;
import com.veritextguard.repository.RoleRepository;
import com.veritextguard.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class AuthSecurityIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private RoleRepository roleRepository;

    @MockitoBean
    private AuditEventRepository auditEventRepository;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    @Test
    void registerStudentSetsActiveAndHashesPasswordWithBCrypt() throws Exception {
        UUID studentRoleId = UUID.fromString("10000000-0000-4000-8000-000000000001");
        when(userRepository.existsByEmail("student1@example.edu")).thenReturn(false);
        when(roleRepository.findByRoleName(RoleName.ROLE_STUDENT))
                .thenReturn(Optional.of(new RoleEntity(studentRoleId, RoleName.ROLE_STUDENT, "Student")));
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        String body = """
                {
                  "email": "student1@example.edu",
                  "fullName": "Alex Rivera",
                  "password": "StrongPassword!2026",
                  "requestedRole": "ROLE_STUDENT"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roleName").value("ROLE_STUDENT"))
                .andExpect(jsonPath("$.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        verify(userRepository).save(argThat(u ->
                u.passwordHash().startsWith("$2")
                        && passwordEncoder.matches("StrongPassword!2026", u.passwordHash())
        ));
        verify(auditEventRepository).save(argThat(a ->
                "USER_REGISTERED".equals(a.actionType()) && "SUCCESS".equals(a.outcome())
        ));
    }

    @Test
    void registerFacultyDefaultsToPendingApproval() throws Exception {
        UUID facultyRoleId = UUID.fromString("10000000-0000-4000-8000-000000000002");
        when(userRepository.existsByEmail("faculty1@example.edu")).thenReturn(false);
        when(roleRepository.findByRoleName(RoleName.ROLE_FACULTY))
                .thenReturn(Optional.of(new RoleEntity(facultyRoleId, RoleName.ROLE_FACULTY, "Faculty")));
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        String body = """
                {
                  "email": "faculty1@example.edu",
                  "fullName": "Dr. Maya Patel",
                  "password": "StrongPassword!2026",
                  "requestedRole": "ROLE_FACULTY"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roleName").value("ROLE_FACULTY"))
                .andExpect(jsonPath("$.accountStatus").value("PENDING_APPROVAL"));

        verify(auditEventRepository).save(argThat(a ->
                "FACULTY_REGISTRATION_PENDING".equals(a.actionType())
        ));
    }

    @Test
    void registerAdminSelfAssignmentIsForbidden() throws Exception {
        String body = """
                {
                  "email": "attacker@example.edu",
                  "fullName": "Self Admin",
                  "password": "StrongPassword!2026",
                  "requestedRole": "ROLE_ADMIN"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_ROLE_NOT_ALLOWED"));
    }

    @Test
    void registerDuplicateEmailReturns409Conflict() throws Exception {
        when(userRepository.existsByEmail("dup@example.edu")).thenReturn(true);

        String body = """
                {
                  "email": "dup@example.edu",
                  "fullName": "Duplicate User",
                  "password": "StrongPassword!2026",
                  "requestedRole": "ROLE_STUDENT"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ERR_EMAIL_EXISTS"));
    }

    @Test
    void loginWithoutCsrfTokenIsRejected403() throws Exception {
        String body = """
                {
                  "email": "student1@example.edu",
                  "password": "StrongPassword!2026"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginActiveUserIssuesHttpOnlySessionAndSupportsMeAndLogout() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.fromString("10000000-0000-4000-8000-000000000001");
        String hash = passwordEncoder.encode("StrongPassword!2026");
        UserEntity user = new UserEntity(
                userId,
                "active@example.edu",
                "Active Student",
                hash,
                roleId,
                RoleName.ROLE_STUDENT,
                AccountStatus.ACTIVE,
                Instant.now(),
                Instant.now()
        );
        when(userRepository.findByEmail("active@example.edu")).thenReturn(Optional.of(user));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        String loginBody = """
                {
                  "email": "active@example.edu",
                  "password": "StrongPassword!2026"
                }
                """;

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("active@example.edu"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        var session = loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        mockMvc.perform(get("/api/v1/auth/me").session((org.springframework.mock.web.MockHttpSession) session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleName").value("ROLE_STUDENT"));

        mockMvc.perform(post("/api/v1/auth/logout")
                        .with(csrf())
                        .session((org.springframework.mock.web.MockHttpSession) session))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("VTG_SESSION=")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")));

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("ERR_UNAUTHORIZED"));
    }

    @Test
    void loginPendingAndRejectedFacultyAreBlockedWith403() throws Exception {
        UUID roleId = UUID.fromString("10000000-0000-4000-8000-000000000002");
        String hash = passwordEncoder.encode("StrongPassword!2026");

        UserEntity pending = new UserEntity(
                UUID.randomUUID(), "pending@example.edu", "Pending Prof", hash,
                roleId, RoleName.ROLE_FACULTY, AccountStatus.PENDING_APPROVAL, Instant.now(), Instant.now()
        );
        UserEntity rejected = new UserEntity(
                UUID.randomUUID(), "rejected@example.edu", "Rejected Prof", hash,
                roleId, RoleName.ROLE_FACULTY, AccountStatus.REJECTED, Instant.now(), Instant.now()
        );

        when(userRepository.findByEmail("pending@example.edu")).thenReturn(Optional.of(pending));
        when(userRepository.findByEmail("rejected@example.edu")).thenReturn(Optional.of(rejected));

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"pending@example.edu","password":"StrongPassword!2026"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCOUNT_PENDING_APPROVAL"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"rejected@example.edu","password":"StrongPassword!2026"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCOUNT_REJECTED"));
    }

    @Test
    void loginWrongPasswordReturns401AndAuditsFailure() throws Exception {
        UUID roleId = UUID.fromString("10000000-0000-4000-8000-000000000001");
        UserEntity student = new UserEntity(
                UUID.randomUUID(), "stu@example.edu", "Student",
                passwordEncoder.encode("CorrectPass!123"),
                roleId, RoleName.ROLE_STUDENT, AccountStatus.ACTIVE, Instant.now(), Instant.now()
        );
        when(userRepository.findByEmail("stu@example.edu")).thenReturn(Optional.of(student));

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"stu@example.edu","password":"WrongPassword!1"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("ERR_INVALID_CREDENTIALS"));

        verify(auditEventRepository).save(argThat(a ->
                "LOGIN_FAILED".equals(a.actionType()) && "FAILURE".equals(a.outcome())
        ));
    }
}
