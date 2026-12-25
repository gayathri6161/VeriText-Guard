package com.veritextguard.repository;

import com.veritextguard.dto.FeedbackResponse;
import com.veritextguard.entity.UserFeedbackEntity;

import java.util.List;
import java.util.UUID;

public interface UserFeedbackRepository {

    UserFeedbackEntity save(UserFeedbackEntity feedback);

    List<FeedbackResponse> findByReportId(UUID reportId);
}
