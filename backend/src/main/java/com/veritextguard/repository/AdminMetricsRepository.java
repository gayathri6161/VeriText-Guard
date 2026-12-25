package com.veritextguard.repository;

import com.veritextguard.dto.AdminMetricsResponse;

public interface AdminMetricsRepository {

    AdminMetricsResponse collectAggregateMetrics();
}
