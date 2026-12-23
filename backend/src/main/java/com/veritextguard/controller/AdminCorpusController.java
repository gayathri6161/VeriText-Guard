package com.veritextguard.controller;

import com.veritextguard.dto.CorpusEntryResponse;
import com.veritextguard.dto.CreateCorpusEntryRequest;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.dto.UpdateCorpusEntryRequest;
import com.veritextguard.entity.CorpusSourceType;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.CorpusManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/corpus")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCorpusController {

    private final CorpusManagementService corpusManagementService;

    public AdminCorpusController(CorpusManagementService corpusManagementService) {
        this.corpusManagementService = corpusManagementService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<CorpusEntryResponse>> listCorpus(
            @RequestParam(required = false) CorpusSourceType sourceType,
            @RequestParam(required = false) Boolean enabledOnly,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(corpusManagementService.listCorpusEntries(sourceType, enabledOnly, search, page, size));
    }

    @PostMapping
    public ResponseEntity<CorpusEntryResponse> createCorpusEntry(
            @AuthenticationPrincipal VeriTextUserPrincipal adminUser,
            @Valid @RequestBody CreateCorpusEntryRequest requestDto,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(corpusManagementService.createCorpusEntry(adminUser, requestDto, request));
    }

    @PatchMapping("/{corpusEntryId}")
    public ResponseEntity<CorpusEntryResponse> updateCorpusEntryStatus(
            @AuthenticationPrincipal VeriTextUserPrincipal adminUser,
            @PathVariable UUID corpusEntryId,
            @Valid @RequestBody UpdateCorpusEntryRequest requestDto,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(
                corpusManagementService.updateCorpusEntryStatus(adminUser, corpusEntryId, requestDto, request)
        );
    }
}
