package com.veritextguard.controller;

import com.veritextguard.dto.ReviewerOptionResponse;
import com.veritextguard.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Exposes minimal active Faculty reviewer options strictly to Students
 * for explicit document-sharing selection (ASM-05) without exposing admin user management.
 */
@RestController
@RequestMapping("/api/v1/reviewers")
public class ReviewerController {

    private final UserRepository userRepository;

    public ReviewerController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<List<ReviewerOptionResponse>> listActiveFacultyReviewers() {
        List<ReviewerOptionResponse> reviewers = userRepository.findActiveFacultyReviewers().stream()
                .map(r -> new ReviewerOptionResponse(r.userId(), r.fullName(), r.email()))
                .toList();
        return ResponseEntity.ok(reviewers);
    }
}
