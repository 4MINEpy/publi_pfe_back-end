package com.tunisys.pfe2026.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tunisys.pfe2026.dto.CreateSectionDTO;
import com.tunisys.pfe2026.dto.DiagramImageRequestDTO;
import com.tunisys.pfe2026.dto.SectionEditResponse;
import com.tunisys.pfe2026.dto.SectionResponse;
import com.tunisys.pfe2026.dto.UpdateSectionDTO;
import com.tunisys.pfe2026.entity.SectionDiagram;
import com.tunisys.pfe2026.service.SectionService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/studies/{studyId}/sections")
@RequiredArgsConstructor
public class SectionController {

    private final SectionService sectionService;

    /**
     * Add a new section to a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping
    public ResponseEntity<SectionResponse> addSection(
            @PathVariable Long studyId,
            @RequestBody CreateSectionDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        SectionResponse response = sectionService.addSection(studyId, dto, username);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Get all sections for a study, ordered by orderNumber.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping
    public ResponseEntity<List<SectionResponse>> getSections(
            @PathVariable Long studyId,
            Authentication authentication) {
        String username = authentication.getName();
        List<SectionResponse> sections = sectionService.getSectionsByStudy(studyId, username);
        return ResponseEntity.ok(sections);
    }

    /**
     * Get a specific section by ID.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping("/{sectionId}")
    public ResponseEntity<SectionResponse> getSection(
            @PathVariable Long studyId,
            @PathVariable Long sectionId,
            Authentication authentication) {
        String username = authentication.getName();
        SectionResponse response = sectionService.getSectionById(sectionId, username);
        return ResponseEntity.ok(response);
    }

    /**
     * Update a section.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PutMapping("/{sectionId}")
    public ResponseEntity<SectionResponse> updateSection(
            @PathVariable Long studyId,
            @PathVariable Long sectionId,
            @RequestBody UpdateSectionDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        SectionResponse response = sectionService.updateSection(sectionId, dto, username);
        return ResponseEntity.ok(response);
    }

    /**
     * Delete a section.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @DeleteMapping("/{sectionId}")
    public ResponseEntity<Void> deleteSection(
            @PathVariable Long studyId,
            @PathVariable Long sectionId,
            Authentication authentication) {
        String username = authentication.getName();
        sectionService.deleteSection(sectionId, username);
        return ResponseEntity.noContent().build();
    }

    /**
     * Get all section edits for a specific section in the current DRAFT version.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping("/{sectionId}/edits/draft")
    public ResponseEntity<List<SectionEditResponse>> getDraftEditsBySection(
            @PathVariable Long studyId,
            @PathVariable Long sectionId,
            Authentication authentication) {
        String username = authentication.getName();
        List<SectionEditResponse> edits = sectionService.getDraftEditsBySection(studyId, sectionId, username);
        return ResponseEntity.ok(edits);
    }

    /**
     * Upload a rendered diagram image for a section diagram.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping("/{sectionId}/diagrams/{diagramId}/image")
    public ResponseEntity<SectionDiagram> uploadDiagramImage(
            @PathVariable Long sectionId,
            @PathVariable Long diagramId,
            @RequestBody DiagramImageRequestDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        SectionDiagram saved = sectionService.saveDiagramImage(sectionId, diagramId, dto.getBase64Image(), username);
        return ResponseEntity.ok(saved);
    }
}
