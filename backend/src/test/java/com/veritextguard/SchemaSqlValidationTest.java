package com.veritextguard;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SchemaSqlValidationTest {

    @Test
    void versionedSqlScriptsExistAndMatchApproved13Entities() throws Exception {
        Path v001 = Path.of("..", "scripts", "sql", "V001__initial_schema.sql");
        Path v002 = Path.of("..", "scripts", "sql", "V002__seed_roles.sql");

        assertThat(Files.exists(v001)).isTrue();
        assertThat(Files.exists(v002)).isTrue();

        String schemaSql = Files.readString(v001);
        List<String> requiredTables = List.of(
                "roles", "users", "uploaded_documents", "document_metadata",
                "text_extraction_records", "processing_jobs", "dataset_provenance",
                "plagiarism_results", "plagiarism_matches", "ai_assessment_results",
                "combined_reports", "user_feedback", "audit_events"
        );
        for (String table : requiredTables) {
            assertThat(schemaSql).contains("CREATE TABLE IF NOT EXISTS " + table);
        }

        assertThat(schemaSql).contains("'PENDING_APPROVAL', 'ACTIVE', 'REJECTED', 'DEACTIVATED'");
        assertThat(schemaSql).doesNotContain("app_configurations");

        String seedSql = Files.readString(v002);
        assertThat(seedSql).contains("'ROLE_STUDENT'");
        assertThat(seedSql).contains("'ROLE_FACULTY'");
        assertThat(seedSql).contains("'ROLE_ADMIN'");
    }
}
