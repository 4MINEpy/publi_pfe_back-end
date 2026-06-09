package com.tunisys.pfe2026.controller;

import com.tunisys.pfe2026.dto.CreateSectionDiagramDTO;
import com.tunisys.pfe2026.dto.DiagramImageRequestDTO;
import com.tunisys.pfe2026.dto.SectionDiagramResponse;
import com.tunisys.pfe2026.service.SectionDiagramService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sections")
@RequiredArgsConstructor
public class SectionDiagramController {

    private final SectionDiagramService sectionDiagramService;

    @PostMapping("/{sectionId}/diagrams")
    public ResponseEntity<SectionDiagramResponse> createDiagram(
            @PathVariable Long sectionId,
            @RequestBody CreateSectionDiagramDTO dto) {
        return ResponseEntity.ok(sectionDiagramService.createDiagram(sectionId, dto));
    }

    @PostMapping("/{sectionId}/diagrams/{diagramId}/image")
    public ResponseEntity<SectionDiagramResponse> uploadDiagramImage(
            @PathVariable Long sectionId,
            @PathVariable Long diagramId,
            @RequestBody DiagramImageRequestDTO dto) {
        return ResponseEntity.ok(sectionDiagramService.saveDiagramImage(sectionId, diagramId, dto.getBase64Image()));
    }

    @GetMapping("/{sectionId}/diagrams")
    public ResponseEntity<List<SectionDiagramResponse>> getDiagrams(
            @PathVariable Long sectionId) {
        return ResponseEntity.ok(sectionDiagramService.getDiagramsBySection(sectionId));
    }
}