package com.veritextguard.service;

import com.veritextguard.dto.HealthResponse;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;

/**
 * Checks application and PostgreSQL readiness without exposing credentials or stack traces.
 */
@Service
public class HealthService {

    private static final int VALIDATION_TIMEOUT_SECONDS = 2;

    private final DataSource dataSource;

    public HealthService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public HealthResponse checkHealth() {
        boolean databaseUp = isDatabaseReachable();
        String overallStatus = databaseUp ? "UP" : "DEGRADED";
        String dbStatus = databaseUp ? "UP" : "DOWN";
        return new HealthResponse(overallStatus, dbStatus, Instant.now());
    }

    private boolean isDatabaseReachable() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(VALIDATION_TIMEOUT_SECONDS);
        } catch (SQLException ex) {
            return false;
        }
    }
}
