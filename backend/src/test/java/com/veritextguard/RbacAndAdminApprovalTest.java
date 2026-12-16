package com.veritextguard;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.AuditEventEntity;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserEntity;
import com.veritextguard.repository.AuditEventRepository;
import com.veritextguard.repository.RoleRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class RbacAndAdminApprovalTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private RoleRepository roleRepository;

    @MockitoBean
    private AuditEventRepository auditEventRepository;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    private VeriTextUserPrincipal principal(RoleName role) {
        return new VeriTextUserPrincipal(new UserEntity(
                UUID.randomUUID(),
                role.name().toLowerCase() + "@example.edu",
                role.name(),
                "$2a$10$hash",
                UUID.randomUUID(),
                role,
                AccountStatus.ACTIVE,
                Instant.now(),
                Instant.now()
        ));
    }

    @Test
    void studentAndFacultyCannotAccessAdminEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users").with(user(principal(RoleName.ROLE_STUDENT))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/admin/audit-logs").with(user(principal(RoleName.ROLE_FACULTY))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCESS_DENIED"));
    }

    @Test
    void adminCanListPendingFacultyAndApproveOrReject() throws Exception {
        UUID facultyId = UUID.randomUUID();
        UserEntity pendingFaculty = new UserEntity(
                facultyId,
                "prof@example.edu",
                "Prof. Lin",
                "$2a$10$hash",
                UUID.fromString("10000000-0000-4000-8000-000000000002"),
                RoleName.ROLE_FACULTY,
                AccountStatus.PENDING_APPROVAL,
                Instant.now(),
                Instant.now()
        );

        when(userRepository.findUsers(RoleName.ROLE_FACULTY, AccountStatus.PENDING_APPROVAL, null, 0, 20))
                .thenReturn(new PagedResponse<>(List.of(pendingFaculty), 0, 20, 1, 1));
        when(userRepository.findById(facultyId)).thenReturn(Optional.of(pendingFaculty));

        VeriTextUserPrincipal admin = principal(RoleName.ROLE_ADMIN);

        mockMvc.perform(get("/api/v1/admin/users")
                        .param("role", "ROLE_FACULTY")
                        .param("status", "PENDING_APPROVAL")
                        .with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("prof@example.edu"))
                .andExpect(jsonPath("$.content[0].accountStatus").value("PENDING_APPROVAL"));

        mockMvc.perform(patch("/api/v1/admin/users/{userId}/status", facultyId)
                        .with(user(admin))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountStatus":"ACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountStatus").value("ACTIVE"));

        verify(userRepository).updateStatus(eq(facultyId), eq(AccountStatus.ACTIVE), any());
        verify(auditEventRepository).save(argThat(a ->
                "FACULTY_APPROVED".equals(a.actionType()) && "SUCCESS".equals(a.outcome())
        ));

        mockMvc.perform(patch("/api/v1/admin/users/{userId}/status", facultyId)
                        .with(user(admin))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountStatus":"REJECTED","reason":"Unverified department email"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountStatus").value("REJECTED"));

        verify(userRepository).updateStatus(eq(facultyId), eq(AccountStatus.REJECTED), any());
        verify(auditEventRepository).save(argThat(a ->
                "FACULTY_REJECTED".equals(a.actionType()) && "SUCCESS".equals(a.outcome())
        ));
    }

    @Test
    void adminCannotDeactivateSoleActiveAdmin() throws Exception {
        UUID adminId = UUID.randomUUID();
        UserEntity soleAdmin = new UserEntity(
                adminId, "admin@example.edu", "Main Admin", "$2a$10$hash",
                UUID.fromString("10000000-0000-4000-8000-000000000003"),
                RoleName.ROLE_ADMIN, AccountStatus.ACTIVE, Instant.now(), Instant.now()
        );
        when(userRepository.findById(adminId)).thenReturn(Optional.of(soleAdmin));
        when(userRepository.countActiveAdmins()).thenReturn(1L);

        mockMvc.perform(patch("/api/v1/admin/users/{userId}/status", adminId)
                        .with(user(principal(RoleName.ROLE_ADMIN)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountStatus":"DEACTIVATED"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ERR_LAST_ACTIVE_ADMIN"));
    }

    @Test
    void adminCanViewAuditLogs() throws Exception {
        AuditEventEntity event = new AuditEventEntity(
                UUID.randomUUID(), Instant.now(), UUID.randomUUID(),
                "ROLE_ADMIN", "FACULTY_APPROVED", "User", UUID.randomUUID(),
                "SUCCESS", "127.0.0.1", "Approved faculty account"
        );
        when(auditEventRepository.findAuditEvents(any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PagedResponse<>(List.of(event), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/admin/audit-logs").with(user(principal(RoleName.ROLE_ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].actionType").value("FACULTY_APPROVED"));
    }
}
