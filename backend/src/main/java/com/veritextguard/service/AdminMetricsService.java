package com.veritextguard.service;

import com.veritextguard.dto.AdminMetricsResponse;
import com.veritextguard.repository.AdminMetricsRepository;
import org.springframework.stereotype.Service;

/**
 * Provides aggregate metadata-only operational metrics for Administrators.
 */
@Service
public class AdminMetricsService {

    private final AdminMetricsRepository adminMetricsRepository;

    public AdminMetricsService(AdminMetricsRepository adminMetricsRepository) {
        this.adminMetricsRepository = adminMetricsRepository;
    }

    public AdminMetricsResponse getAggregateMetrics() {
        return adminMetricsRepository.collectAggregateMetrics();
    }
}
