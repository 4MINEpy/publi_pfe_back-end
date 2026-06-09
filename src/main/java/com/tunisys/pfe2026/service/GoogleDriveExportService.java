package com.tunisys.pfe2026.service;

import com.google.api.client.http.ByteArrayContent;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.Permission;
import com.tunisys.pfe2026.dto.ExportResponse;
import com.tunisys.pfe2026.dto.StudyResponse;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

@Service
@RequiredArgsConstructor
public class GoogleDriveExportService {

    private final Drive googleDriveService;
    private final StudyService studyService;

    @Value("${google.drive.folder-id}")
    private String folderId;

    public ExportResponse exportStudy(Long studyId, String format, String username) throws IOException {
    StudyResponse study = studyService.getStudyById(studyId, username);

    String content = buildHtmlContent(study);
    String fileName = sanitizeFileName(study.getTitle()) + "_" + studyId + ".html";

    byte[] fileBytes = content.getBytes(StandardCharsets.UTF_8);

    // Build file metadata — parent is the shared folder
    File fileMetadata = new File();
    fileMetadata.setName(fileName);
    fileMetadata.setMimeType("text/html");
    fileMetadata.setParents(Collections.singletonList(folderId));

    // Upload using multipart (simpler than resumable for small files)
    ByteArrayContent mediaContent = new ByteArrayContent("text/html", fileBytes);

    File uploaded = googleDriveService.files().create(fileMetadata, mediaContent)
            .setFields("id, name, webViewLink, webContentLink")
            .execute();

    // Make readable by anyone with the link
    Permission permission = new Permission();
    permission.setType("anyone");
    permission.setRole("reader");
    googleDriveService.permissions().create(uploaded.getId(), permission).execute();

    return ExportResponse.builder()
            .fileId(uploaded.getId())
            .fileName(uploaded.getName())
            .webViewLink(uploaded.getWebViewLink())
            .webContentLink(uploaded.getWebContentLink())
            .build();
}

    private String buildHtmlContent(StudyResponse study) {
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html><head>")
            .append("<meta charset='UTF-8'>")
            .append("<title>").append(study.getTitle()).append("</title>")
            .append("<style>")
            .append("body { font-family: Arial, sans-serif; max-width: 900px; margin: 40px auto; padding: 0 20px; color: #333; }")
            .append("h1 { color: #c0392b; border-bottom: 2px solid #c0392b; padding-bottom: 10px; }")
            .append("h2 { color: #2c3e50; margin-top: 30px; }")
            .append(".meta { color: #666; font-size: 14px; margin-bottom: 30px; }")
            .append(".section { margin-bottom: 40px; }")
            .append("</style>")
            .append("</head><body>")
            .append("<h1>").append(study.getTitle()).append("</h1>")
            .append("<div class='meta'>")
            .append("<p><strong>Objectives:</strong> ").append(study.getObjectives() != null ? study.getObjectives() : "").append("</p>")
            .append("<p><strong>Technologies:</strong> ").append(study.getTechnologies() != null ? study.getTechnologies() : "").append("</p>")
            .append("</div>");

        if (study.getSections() != null) {
            for (var section : study.getSections()) {
                html.append("<div class='section'>")
                    .append("<h2>").append(section.getTitle()).append("</h2>")
                    .append(section.getContent() != null ? section.getContent() : "")
                    .append("</div>");
            }
        }

        html.append("</body></html>");
        return html.toString();
    }

    private String sanitizeFileName(String name) {
        if (name == null) return "study";
        return name.replaceAll("[^a-zA-Z0-9\\-_]", "_");
    }
}