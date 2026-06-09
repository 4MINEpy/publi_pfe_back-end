package com.tunisys.pfe2026.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tunisys.pfe2026.dto.AddTemplateToStudyDTO;
import com.tunisys.pfe2026.dto.CreateStudyDTO;
import com.tunisys.pfe2026.dto.RejectStudyDTO;
import com.tunisys.pfe2026.dto.SaveAfterRevertDTO;
import com.tunisys.pfe2026.dto.SectionEditResponse;
import com.tunisys.pfe2026.dto.StudyResponse;
import com.tunisys.pfe2026.dto.StudyVersionResponse;
import com.tunisys.pfe2026.dto.SubmitStudyDTO;
import com.tunisys.pfe2026.dto.UpdateStudyDTO;
import com.tunisys.pfe2026.entity.StudyStatus;
import com.tunisys.pfe2026.service.SectionLockService;
import com.tunisys.pfe2026.service.SectionService;
import com.tunisys.pfe2026.service.StudyService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/studies")
@RequiredArgsConstructor
public class StudyController {

    private final StudyService studyService;
    private final SectionService sectionService;
    private final SectionLockService sectionLockService;

    /**
     * Create a new study for the authenticated user.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping
    public ResponseEntity<StudyResponse> createStudy(
            @RequestBody CreateStudyDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        StudyResponse response = studyService.createStudy(dto, username);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Get all non-archived studies for the authenticated user.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping
    public ResponseEntity<List<StudyResponse>> getMyStudies(Authentication authentication) {
        String username = authentication.getName();
        List<StudyResponse> studies = studyService.getStudiesByUser(username);
        return ResponseEntity.ok(studies);
    }

    /**
     * Get All studies for the admin (non-archived).
     **/
    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/all")
    public ResponseEntity<List<StudyResponse>> getAllStudies() {
        List<StudyResponse> studies = studyService.getAllStudies();
        return ResponseEntity.ok(studies);
    }

    /**
     * Get studies assigned to the manager for review.
     */
    @PreAuthorize("hasAuthority('MANAGER')")
    @GetMapping("/review")
    public ResponseEntity<List<StudyResponse>> getStudiesForReview(Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.ok(studyService.getStudiesForReview(username));
    }

    /**
     * Get review details for a specific study.
     */
    @PreAuthorize("hasAuthority('MANAGER')")
    @GetMapping("/review/{id}")
    public ResponseEntity<StudyResponse> getStudyForReview(
            @PathVariable Long id,
            Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.ok(studyService.getStudyForReview(id, username));
    }

    /**
     * Approve a study under review.
     */
    @PreAuthorize("hasAuthority('MANAGER')")
    @PostMapping("/review/{id}/approve")
    public ResponseEntity<Void> approveStudyForReview(
            @PathVariable Long id,
            Authentication authentication) {
        String username = authentication.getName();
        studyService.approveStudyForReview(id, username);
        return ResponseEntity.noContent().build();
    }

    /**
     * Reject a study under review.
     */
    @PreAuthorize("hasAuthority('MANAGER')")
    @PostMapping("/review/{id}/reject")
    public ResponseEntity<Void> rejectStudyForReview(
            @PathVariable Long id,
            @RequestBody RejectStudyDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        studyService.rejectStudyForReview(id, dto != null ? dto.getReason() : null, username);
        return ResponseEntity.noContent().build();
    }

    /**
     * Get a specific study by ID (only if owned by the authenticated user).
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping("/{id}")
    public ResponseEntity<StudyResponse> getStudy(
            @PathVariable Long id,
            Authentication authentication) {
        String username = authentication.getName();
        StudyResponse response = studyService.getStudyById(id, username);
        return ResponseEntity.ok(response);
    }

    /**
     * Return the usernames of users who currently hold a section lock anywhere in this study.
     * Used by the editor topbar to show "who's editing right now".
     */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}/active-collaborators")
    public ResponseEntity<List<String>> getActiveCollaborators(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(sectionLockService.getActiveCollaborators(id));
    }

    /**
     * Update a study's details (only if owned by the authenticated user).
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PutMapping("/{id}")
    public ResponseEntity<StudyResponse> updateStudy(
            @PathVariable Long id,
            @RequestBody UpdateStudyDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        StudyResponse response = studyService.updateStudy(id, dto, username);
        return ResponseEntity.ok(response);
    }

    /**
     * Update a study's status (only if owned by the authenticated user).
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PatchMapping("/{id}/status")
    public ResponseEntity<StudyResponse> updateStudyStatus(
            @PathVariable Long id,
            @RequestParam StudyStatus status,
            Authentication authentication) {
        String username = authentication.getName();
        StudyResponse response = studyService.updateStudyStatus(id, status, username);
        return ResponseEntity.ok(response);
    }

    /**
     * Submit a study for manager review and create a version.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping("/{id}/submit")
    public ResponseEntity<StudyVersionResponse> submitStudy(
            @PathVariable Long id,
            @RequestBody(required = false) SubmitStudyDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        StudyVersionResponse version = studyService.submitStudy(id, dto, username);
        return ResponseEntity.ok(version);
    }

    /**
     * Get all versions of a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping("/{id}/versions")
    public ResponseEntity<List<StudyVersionResponse>> getStudyVersions(
            @PathVariable Long id,
            Authentication authentication) {
        String username = authentication.getName();
        List<StudyVersionResponse> versions = studyService.getStudyVersions(id, username);
        return ResponseEntity.ok(versions);
    }

    /**
     * Get a specific version of a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping("/{id}/versions/{versionId}")
    public ResponseEntity<StudyVersionResponse> getStudyVersion(
            @PathVariable Long id,
            @PathVariable Long versionId,
            Authentication authentication) {
        String username = authentication.getName();
        StudyVersionResponse version = studyService.getStudyVersion(id, versionId, username);
        return ResponseEntity.ok(version);
    }

    /**
     * Get the current draft version of a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping("/{id}/draft")
    public ResponseEntity<StudyVersionResponse> getDraft(
            @PathVariable Long id,
            Authentication authentication) {
        String username = authentication.getName();
        StudyVersionResponse draft = studyService.getDraft(id, username);
        return ResponseEntity.ok(draft);
    }

    /**
     * Get all section edits for the current DRAFT version of a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping("/{id}/versions/draft/edits")
    public ResponseEntity<List<SectionEditResponse>> getDraftEdits(
            @PathVariable Long id,
            Authentication authentication) {
        String username = authentication.getName();
        List<SectionEditResponse> edits = sectionService.getDraftEditsByStudy(id, username);
        return ResponseEntity.ok(edits);
    }

    /**
     * Revert a study to a previous version.
     * This is a "view/load" action - only loads old version into Study.sections.
     * Draft is NOT touched until saveAfterRevert is called.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping("/{id}/revert/{versionId}")
    public ResponseEntity<StudyResponse> revertToVersion(
            @PathVariable Long id,
            @PathVariable Long versionId,
            Authentication authentication) {
        String username = authentication.getName();
        StudyResponse response = studyService.revertToVersion(id, versionId, username);
        return ResponseEntity.ok(response);
    }

    /**
     * Save changes after a revert operation.
     * Freezes the current draft as-is (with its original content before revert),
     * then creates a new draft with the current Study.sections content.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping("/{id}/save-after-revert")
    public ResponseEntity<StudyVersionResponse> saveAfterRevert(
            @PathVariable Long id,
            @RequestBody SaveAfterRevertDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        StudyVersionResponse version = studyService.saveAfterRevert(id, dto.getChangesSummary(), username);
        return ResponseEntity.ok(version);
    }

    /**
     * Soft-delete (archive) a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PatchMapping("/{id}/archive")
    public ResponseEntity<Void> archiveStudy(
            @PathVariable Long id,
            Authentication authentication) {
        String username = authentication.getName();
        studyService.archiveStudy(id, username);
        return ResponseEntity.noContent().build();
    }

    /**
     * Permanently delete a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStudy(
            @PathVariable Long id,
            Authentication authentication) {
        String username = authentication.getName();
        studyService.deleteStudy(id, username);
        return ResponseEntity.noContent().build();
    }

    /**
     * Attach a template to a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping("/{id}/templates")
    public ResponseEntity<StudyResponse> addTemplateToStudy(
            @PathVariable Long id,
            @RequestBody AddTemplateToStudyDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        StudyResponse response = studyService.addTemplateToStudy(id, dto.getTemplateId(), username);
        return ResponseEntity.ok(response);
    }

    /**
     * Detach a template from a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @DeleteMapping("/{id}/templates/{templateId}")
    public ResponseEntity<StudyResponse> removeTemplateFromStudy(
            @PathVariable Long id,
            @PathVariable Long templateId,
            Authentication authentication) {
        String username = authentication.getName();
        StudyResponse response = studyService.removeTemplateFromStudy(id, templateId, username);
        return ResponseEntity.ok(response);
    }
}
