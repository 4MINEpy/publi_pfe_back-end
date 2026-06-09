package com.tunisys.pfe2026.controller;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.PatchMapping;
import com.tunisys.pfe2026.dto.AnalyzeCategoryRequest;
import com.tunisys.pfe2026.dto.CategoryFeedbackRequest;
import com.tunisys.pfe2026.dto.CategorySuggestionResponse;
import com.tunisys.pfe2026.dto.CategoryUsageResponse;
import com.tunisys.pfe2026.dto.ChunkUsageResponse;
import com.tunisys.pfe2026.dto.DocumentUsageResponse;
import com.tunisys.pfe2026.dto.UpdateDocumentDTO;
import com.tunisys.pfe2026.dto.CreateDocumentTextDTO;
import com.tunisys.pfe2026.dto.DocumentResponse;
import com.tunisys.pfe2026.dto.DocumentValidationRequest;
import com.tunisys.pfe2026.dto.DocumentValidationResponse;
import com.tunisys.pfe2026.dto.SaveDocumentWithChunksDTO;
import com.tunisys.pfe2026.entity.DocumentCategory;
import com.tunisys.pfe2026.service.ChunkAnalyticsService;
import com.tunisys.pfe2026.service.DocumentCategoryService;
import com.tunisys.pfe2026.service.DocumentService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;
    private final ChunkAnalyticsService chunkAnalyticsService;
    private final DocumentCategoryService documentCategoryService;

    @PreAuthorize("hasAuthority('ADMIN')")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentResponse> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam("category") DocumentCategory category,
            @RequestParam(value = "title", required = false) String title,
            Principal principal) throws IOException {
        DocumentResponse response = documentService.uploadDocument(file, category, title, principal.getName());
        return ResponseEntity.ok(response);
    }
    @PreAuthorize("hasAuthority('ADMIN')")
    @PatchMapping("/{id}")
    public ResponseEntity<DocumentResponse> updateDocument(
            @PathVariable Long id,
            @RequestBody UpdateDocumentDTO dto) {
        return ResponseEntity.ok(documentService.updateDocument(id, dto));
    }
    @PreAuthorize("hasAuthority('ADMIN')")
    @PostMapping("/text")
    public ResponseEntity<DocumentResponse> createFromText(
            @RequestBody CreateDocumentTextDTO dto,
            Principal principal) {
        DocumentResponse response = documentService.createFromText(dto, principal.getName());
        return ResponseEntity.ok(response);
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping
    public ResponseEntity<List<DocumentResponse>> getAllDocuments() {
        return ResponseEntity.ok(documentService.getAllDocuments());
    }

    /** List soft-deleted (archived) documents for the admin archive page. */
    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/archived")
    public ResponseEntity<List<DocumentResponse>> getArchivedDocuments() {
        return ResponseEntity.ok(documentService.getArchivedDocuments());
    }

    /** Un-archive a previously soft-deleted document. */
    @PreAuthorize("hasAuthority('ADMIN')")
    @PatchMapping("/{id}/restore")
    public ResponseEntity<DocumentResponse> restoreDocument(@PathVariable Long id) {
        return ResponseEntity.ok(documentService.restoreDocument(id));
    }

    /**
     * Permanently remove an archived document (file + chunks + row).
     * Refuses to act on non-archived documents — the admin must
     * soft-delete first.
     */
    @PreAuthorize("hasAuthority('ADMIN')")
    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<Void> permanentlyDeleteDocument(@PathVariable Long id) throws IOException {
        documentService.permanentlyDeleteDocument(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/chunk-usage/top")
    public ResponseEntity<List<ChunkUsageResponse>> getTopChunkUsage(
            @RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(chunkAnalyticsService.getTopUsedChunks(limit));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/usage/top-documents")
    public ResponseEntity<List<DocumentUsageResponse>> getTopDocumentUsage(
            @RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(chunkAnalyticsService.getTopUsedDocuments(limit));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/usage/by-category")
    public ResponseEntity<List<CategoryUsageResponse>> getUsageByCategory() {
        return ResponseEntity.ok(chunkAnalyticsService.getCategoryUsageBreakdown());
    }

    @GetMapping("/{id}/file")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Resource> serveFile(@PathVariable Long id) throws IOException {
        return documentService.serveFile(id);
    }
    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<DocumentResponse> getDocument(@PathVariable Long id) {
        return ResponseEntity.ok(documentService.getDocument(id));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocument(@PathVariable Long id) throws IOException {
        documentService.deleteDocument(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Validate document content and generate chunk preview
     */
    @PreAuthorize("hasAuthority('ADMIN')")
    @PostMapping("/validate")
    public ResponseEntity<DocumentValidationResponse> validateDocument(
            @RequestBody DocumentValidationRequest request) {
        DocumentValidationResponse response = documentService.validateDocument(
                request.getDocumentText(),
                request.getTitle(),
                request.getCategory()
        );
        return ResponseEntity.ok(response);
    }

    /**
     * Save document with user-edited chunks after validation
     */
    @PreAuthorize("hasAuthority('ADMIN')")
    @PostMapping("/save-with-chunks")
    public ResponseEntity<DocumentResponse> saveDocumentWithChunks(
            @RequestBody SaveDocumentWithChunksDTO dto,
            Principal principal) throws IOException {
        DocumentResponse response = documentService.saveDocumentWithChunks(dto, principal.getName());
        return ResponseEntity.ok(response);
    }

    /**
     * Extract text from document and prepare for validation
     */
    @PreAuthorize("hasAuthority('ADMIN')")
    @PostMapping(value = "/extract-and-prepare", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<java.util.Map<String, String>> extractAndPrepare(
            @RequestParam("file") MultipartFile file,
            @RequestParam("category") DocumentCategory category,
            @RequestParam(value = "title", required = false) String title) throws IOException {
        java.util.Map<String, String> result = documentService.extractAndPrepareDocument(file, category, title);
        return ResponseEntity.ok(result);
    }

    /**
     * "Analyze category with AI" — calls the FastAPI classifier sidecar
     * and returns its suggestion. The admin sees this in the UI but
     * always makes the final choice (response carries
     * human_override_required=true).
     *
     * Returns 503 if the classifier is down so the frontend can fall
     * back to manual selection without blocking the upload flow.
     */
    @PreAuthorize("hasAuthority('ADMIN')")
    @PostMapping("/analyze-category")
    public ResponseEntity<CategorySuggestionResponse> analyzeCategory(
            @RequestBody AnalyzeCategoryRequest request) {
        return ResponseEntity.ok(
                documentCategoryService.suggest(request.text(), request.topK()));
    }

    /**
     * Records the admin's final category choice (predicted vs chosen)
     * for future classifier retraining. Fire-and-forget on our side:
     * if the classifier is unreachable, we log and return 202 anyway so
     * the upload UI doesn't show a misleading error.
     */
    @PreAuthorize("hasAuthority('ADMIN')")
    @PostMapping("/category-feedback")
    public ResponseEntity<Void> recordCategoryFeedback(
            @RequestBody CategoryFeedbackRequest request,
            Principal principal) {
        documentCategoryService.recordOverride(request, principal.getName());
        return ResponseEntity.accepted().build();
    }
}
