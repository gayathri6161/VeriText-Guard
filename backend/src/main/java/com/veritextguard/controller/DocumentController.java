package com.veritextguard.controller;

import com.veritextguard.dto.DocumentDetailResponse;
import com.veritextguard.dto.DocumentSummaryResponse;
import com.veritextguard.dto.DocumentUploadResponse;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.dto.ShareReviewerRequest;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.DocumentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<DocumentUploadResponse> uploadDocument(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "documentTitle", required = false) String documentTitle,
            @RequestParam(value = "courseOrContextTag", required = false) String courseOrContextTag,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(documentService.uploadDocument(currentUser, file, documentTitle, courseOrContextTag, request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<PagedResponse<DocumentSummaryResponse>> listDocuments(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(documentService.listAccessibleDocuments(currentUser, search, page, size, request));
    }

    @GetMapping("/{documentId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<DocumentDetailResponse> getDocumentDetail(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID documentId,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(documentService.getDocumentDetail(currentUser, documentId, request));
    }

    @PatchMapping("/{documentId}/reviewer")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<DocumentDetailResponse> shareWithReviewer(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID documentId,
            @RequestBody(required = false) ShareReviewerRequest shareRequest,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(documentService.updateReviewerSharing(currentUser, documentId, shareRequest, request));
    }

    @DeleteMapping("/{documentId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'FACULTY')")
    public ResponseEntity<Void> deleteDocument(
            @AuthenticationPrincipal VeriTextUserPrincipal currentUser,
            @PathVariable UUID documentId,
            HttpServletRequest request
    ) {
        documentService.deleteDocument(currentUser, documentId, request);
        return ResponseEntity.noContent().build();
    }
}
