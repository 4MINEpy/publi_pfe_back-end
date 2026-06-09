package com.tunisys.pfe2026.controller;

import com.tunisys.pfe2026.dto.ExportResponse;
import com.tunisys.pfe2026.service.AzureBlobExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/studies")
@RequiredArgsConstructor
public class AzureExportController {

    private final AzureBlobExportService azureBlobExportService;

    @PostMapping(value = "/{studyId}/azureexport/drive", consumes = "multipart/form-data")
    public ResponseEntity<ExportResponse> exportToAzure(
            @PathVariable Long studyId,
            @RequestParam("format") String format,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        try {
            ExportResponse response = azureBlobExportService.exportStudyFile(
                    studyId,
                    authentication.getName(),
                    format,
                    file
            );
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.internalServerError().build();
        }
    }
}