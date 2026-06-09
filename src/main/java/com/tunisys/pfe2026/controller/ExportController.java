package com.tunisys.pfe2026.controller;

import com.tunisys.pfe2026.dto.ExportResponse;
import com.tunisys.pfe2026.dto.ExportStudyDTO;
import com.tunisys.pfe2026.service.GoogleDriveExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/studies")
@RequiredArgsConstructor
public class ExportController {

    private final GoogleDriveExportService googleDriveExportService;

    @PostMapping("/{studyId}/export/drive")
    public ResponseEntity<ExportResponse> exportToDrive(
            @PathVariable Long studyId,
            @RequestBody ExportStudyDTO dto,
            Authentication authentication) throws Exception {

        ExportResponse response = googleDriveExportService.exportStudy(
                studyId,
                dto.getFormat(),
                authentication.getName()
        );
        return ResponseEntity.ok(response);
    }
}