package com.veritextguard;

import com.veritextguard.entity.RoleName;
import com.veritextguard.service.DocumentAccessPolicy;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentAccessPolicyTest {

    private final DocumentAccessPolicy policy = new DocumentAccessPolicy();

    @Test
    void enforcesStudentFacultyIsolationAndAdminMetadataScope() {
        UUID studentA = UUID.randomUUID();
        UUID studentB = UUID.randomUUID();
        UUID faculty1 = UUID.randomUUID();
        UUID faculty2 = UUID.randomUUID();
        UUID admin = UUID.randomUUID();

        // Student accesses own unshared document, never Student B's
        assertThat(policy.canAccessDocumentContent(studentA, RoleName.ROLE_STUDENT, studentA, null)).isTrue();
        assertThat(policy.canAccessDocumentContent(studentA, RoleName.ROLE_STUDENT, studentB, null)).isFalse();

        // Faculty accesses own upload and explicitly shared document, never unshared private student doc
        assertThat(policy.canAccessDocumentContent(faculty1, RoleName.ROLE_FACULTY, faculty1, null)).isTrue();
        assertThat(policy.canAccessDocumentContent(faculty1, RoleName.ROLE_FACULTY, studentA, faculty1)).isTrue();
        assertThat(policy.canAccessDocumentContent(faculty2, RoleName.ROLE_FACULTY, studentA, faculty1)).isFalse();
        assertThat(policy.canAccessDocumentContent(faculty1, RoleName.ROLE_FACULTY, studentA, null)).isFalse();

        // Admin cannot access raw document content
        assertThat(policy.canAccessDocumentContent(admin, RoleName.ROLE_ADMIN, studentA, null)).isFalse();

        // Only owning student can share with a faculty reviewer
        assertThat(policy.canShareDocumentWithReviewer(studentA, RoleName.ROLE_STUDENT, studentA)).isTrue();
        assertThat(policy.canShareDocumentWithReviewer(studentB, RoleName.ROLE_STUDENT, studentA)).isFalse();
        assertThat(policy.canShareDocumentWithReviewer(faculty1, RoleName.ROLE_FACULTY, studentA)).isFalse();
    }
}
