package com.tunisys.pfe2026.service;

import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.sas.BlobSasPermission;
import com.azure.storage.blob.sas.BlobServiceSasSignatureValues;
import com.tunisys.pfe2026.dto.ExportResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
public class AzureBlobExportService {

    private final BlobContainerClient blobContainerClient;
    private final StudyService studyService;

    public ExportResponse exportStudyFile(Long studyId, String username, String format, MultipartFile file) throws IOException {
        // Validate ownership/access
        studyService.getStudyById(studyId, username);

        String baseName = sanitizeFileName(file.getOriginalFilename());
        String extension = format.equalsIgnoreCase("pdf") ? ".pdf" : ".docx";
        String fileName = baseName.endsWith(extension) ? baseName : baseName + extension;

        byte[] fileBytes = file.getBytes();

        // Upload to Azure Blob Storage
        BlobClient blobClient = blobContainerClient.getBlobClient(fileName);
        blobClient.upload(new ByteArrayInputStream(fileBytes), fileBytes.length, true);

        // Generate SAS URL (7 days)
        BlobSasPermission permission = new BlobSasPermission().setReadPermission(true);
        BlobServiceSasSignatureValues sasValues = new BlobServiceSasSignatureValues(
                OffsetDateTime.now().plusDays(7), permission);
        String sasToken = blobClient.generateSas(sasValues);
        String sasUrl = blobClient.getBlobUrl() + "?" + sasToken;

        return ExportResponse.builder()
                .fileId(fileName)
                .fileName(fileName)
                .webViewLink(sasUrl)
                .webContentLink(sasUrl)
                .build();
    }

    private String sanitizeFileName(String name) {
        if (name == null || name.isBlank()) return "study";
        return name.replaceAll("[^a-zA-Z0-9\\-_]", "_");
    }
}