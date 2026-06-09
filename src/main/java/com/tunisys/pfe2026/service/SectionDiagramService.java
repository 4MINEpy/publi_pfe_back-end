package com.tunisys.pfe2026.service;

import com.tunisys.pfe2026.dto.CreateSectionDiagramDTO;
import com.tunisys.pfe2026.dto.DiagramImageRequestDTO;
import com.tunisys.pfe2026.dto.SectionDiagramResponse;
import com.tunisys.pfe2026.entity.Section;
import com.tunisys.pfe2026.entity.SectionDiagram;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.SectionDiagramRepository;
import com.tunisys.pfe2026.repository.SectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SectionDiagramService {

    private final SectionDiagramRepository sectionDiagramRepository;
    private final SectionRepository sectionRepository;

    @Value("${app.diagrams.upload-dir}")
    private String uploadDir;

    @Transactional
    public SectionDiagramResponse createDiagram(Long sectionId, CreateSectionDiagramDTO dto) {
        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found: " + sectionId));

        SectionDiagram diagram = SectionDiagram.builder()
                .section(section)
                .diagramType(dto.getDiagramType())
                .diagramCode(dto.getDiagramCode())
                .orderNumber(dto.getOrderNumber() != null ? dto.getOrderNumber() : 0)
                .isGeneratedByAI(dto.getIsGeneratedByAI() != null && dto.getIsGeneratedByAI())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        SectionDiagram saved = sectionDiagramRepository.save(diagram);
        return toResponse(saved);
    }

    @Transactional
    public SectionDiagramResponse saveDiagramImage(Long sectionId, Long diagramId, String base64Image) {
        SectionDiagram diagram = sectionDiagramRepository.findById(diagramId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagram not found: " + diagramId));

        if (!diagram.getSection().getId().equals(sectionId)) {
            throw new ResourceNotFoundException("Diagram does not belong to section: " + sectionId);
        }

        try {
            byte[] imageBytes = Base64.getDecoder().decode(base64Image);
            Path dirPath = Paths.get(uploadDir, String.valueOf(sectionId));
            Files.createDirectories(dirPath);
            String filename = diagramId + ".png";
            Path filePath = dirPath.resolve(filename);
            Files.write(filePath, imageBytes);
            String relativePath = sectionId + "/" + filename;
            diagram.setDiagramImagePath(relativePath);
            diagram.setUpdatedAt(Instant.now());
            SectionDiagram saved = sectionDiagramRepository.save(diagram);
            return toResponse(saved);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save diagram image", e);
        }
    }

    @Transactional(readOnly = true)
    public List<SectionDiagramResponse> getDiagramsBySection(Long sectionId) {
        return sectionDiagramRepository.findBySectionIdOrderByOrderNumber(sectionId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private SectionDiagramResponse toResponse(SectionDiagram diagram) {
        return SectionDiagramResponse.builder()
                .id(diagram.getId())
                .diagramType(diagram.getDiagramType())
                .diagramCode(diagram.getDiagramCode())
                .diagramImagePath(diagram.getDiagramImagePath())
                .isGeneratedByAI(diagram.isGeneratedByAI())
                .orderNumber(diagram.getOrderNumber())
                .createdAt(diagram.getCreatedAt() != null ? diagram.getCreatedAt().toString() : null)
                .updatedAt(diagram.getUpdatedAt() != null ? diagram.getUpdatedAt().toString() : null)
                .build();
    }
}