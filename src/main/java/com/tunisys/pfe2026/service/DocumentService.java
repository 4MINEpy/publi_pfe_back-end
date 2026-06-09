package com.tunisys.pfe2026.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Locale;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.tunisys.pfe2026.dto.UpdateDocumentDTO;

import com.tunisys.pfe2026.dto.CreateDocumentTextDTO;
import com.tunisys.pfe2026.dto.DocumentResponse;
import com.tunisys.pfe2026.dto.DocumentValidationResponse;
import com.tunisys.pfe2026.dto.SaveDocumentWithChunksDTO;
import com.tunisys.pfe2026.entity.Document;
import com.tunisys.pfe2026.entity.DocumentCategory;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.exception.DuplicateDocumentException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.DocumentRepository;
import com.tunisys.pfe2026.repository.UserRepository;
import lombok.RequiredArgsConstructor;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final TextExtractorService textExtractorService;
    private final ChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final JdbcTemplate jdbcTemplate;
    private final AiService aiService;

    @Value("${app.upload-dir}")
    private String uploadDir;

    @Transactional
    public DocumentResponse uploadDocument(MultipartFile file, DocumentCategory category,
                                           String title, String username) throws IOException {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new RuntimeException("User not found: " + username);
        }

        // Save file to disk
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(uploadPath);
        String storedFilename = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path targetPath = uploadPath.resolve(storedFilename);
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        // Extract text
        String text;
        try (InputStream is = file.getInputStream()) {
            text = textExtractorService.extract(is, file.getContentType());
        }

        // Dedup guardrail: reject if identical content already in corpus.
        // Done AFTER we have the file on disk only because we need the
        // extracted text — clean up the orphan file before throwing.
        String hash = sha256(text);
        rejectIfDuplicate(hash, targetPath);

        // Build document
        String docTitle = (title != null && !title.isBlank()) ? title : file.getOriginalFilename();
        Document document = Document.builder()
                .title(docTitle)
                .filePath(targetPath.toString())
                .fileType(file.getContentType())
                .category(category)
                .uploadedAt(Instant.now())
                .user(user)
                .contentHash(hash)
                .build();

        // Save document first (without chunks)
        Document saved = documentRepository.save(document);

        // Chunk, embed, and insert via native SQL
        int chunkCount = createAndInsertChunks(text, saved);

        return toResponse(saved, chunkCount);
    }
    @Transactional
    public DocumentResponse updateDocument(Long id, UpdateDocumentDTO dto) {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Document not found: " + id));

        if (dto.getTitle() != null && !dto.getTitle().isBlank()) {
            document.setTitle(dto.getTitle());
        }
        if (dto.getCategory() != null) {
            document.setCategory(dto.getCategory());
        }

        Document updated = documentRepository.save(document);
        return toResponse(updated);
    }
    @Transactional
    public DocumentResponse createFromText(CreateDocumentTextDTO dto, String username) {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new RuntimeException("User not found: " + username);
        }

        String hash = sha256(dto.getText());
        rejectIfDuplicate(hash, null);

        Document document = Document.builder()
                .title(dto.getTitle())
                .rawText(dto.getText())
                .fileType("text/plain")
                .category(dto.getCategory())
                .uploadedAt(Instant.now())
                .user(user)
                .contentHash(hash)
                .build();

        Document saved = documentRepository.save(document);

        int chunkCount = createAndInsertChunks(dto.getText(), saved);

        return toResponse(saved, chunkCount);
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> getAllDocuments() {
        return documentRepository.findByIsArchivedFalseOrderByUploadedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DocumentResponse getDocument(Long id) {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Document not found: " + id));
        return toResponse(document);
    }

    @Transactional
    public void deleteDocument(Long id) throws IOException {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Document not found: " + id));

        // Delete file from disk if it exists

        document.setIsArchived(true);
    }

    /**
     * Extract text from a file and return it with the stored file path.
     * Also runs the dedup guardrail: if the extracted content matches a
     * document already in the corpus (active or archived), we abort and
     * remove the file that was just persisted to disk so we don't leave
     * orphans behind. The frontend's upload flow calls this FIRST, so
     * rejecting here aborts the entire upload before any chunks or
     * embeddings get computed.
     */
    public java.util.Map<String, String> extractAndPrepareDocument(
            MultipartFile file,
            DocumentCategory category,
            String title) throws IOException {

        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(uploadPath);
        String storedFilename = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path targetPath = uploadPath.resolve(storedFilename);
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        String text;
        try (InputStream is = file.getInputStream()) {
            text = textExtractorService.extract(is, file.getContentType());
        }

        String hash = sha256(text);
        rejectIfDuplicate(hash, targetPath);

        java.util.Map<String, String> result = new java.util.HashMap<>();
        result.put("filePath", targetPath.toString());
        result.put("extractedText", text);
        result.put("contentHash", hash);
        return result;
    }

    /**
     * Validate document content using AI and generate chunk preview.
     */
    public DocumentValidationResponse validateDocument(String text, String title, String category) {
        if (text == null || text.isBlank()) {
            return DocumentValidationResponse.builder()
                    .isValid(false)
                    .message("Document is empty")
                    .reason("The document contains no extractable text")
                    .chunks(List.of())
                    .build();
        }

        String validationPrompt = String.format(
            "You are a document relevance classifier for Tunisys, an IT services company " +
                "specializing in digital transformation for the banking and financial sector.\n\n" +

                "A document is RELEVANT if it relates to ANY of the following:\n" +
                "- Banking, finance, or insurance industry (operations, strategy, regulation, trends)\n" +
                "- Digital transformation, innovation, or modernization in financial institutions\n" +
                "- Artificial intelligence, machine learning, or data analytics (especially in finance/banking)\n" +
                "- AI-driven strategy, automation, or intelligent systems in any business context\n" +
                "- Software engineering: development, architecture, code review, DevOps, APIs\n" +
                "- IT project management, governance, or delivery methodologies (Agile, Scrum, etc.)\n" +
                "- Cybersecurity, compliance, or risk management in tech/finance contexts\n" +
                "- Technical documentation, system design, or enterprise architecture\n" +
                "- Business strategy or consulting related to technology adoption\n\n" +

                "A document is IRRELEVANT only if it is clearly unrelated to IT, finance, or business.\n\n" +

                "Document Title: %s\n" +
                "Category: %s\n" +
                "Content:\n%s\n\n" +

                "You MUST respond using exactly this XML format and nothing else:\n" +
                "<decision>APPROVED</decision>\n" +
                "<reason>Brief reason here (max 100 chars)</reason>\n\n" +
                "Use APPROVED if relevant, REJECTED if not.",
            title,
            category,
            text.substring(0, Math.min(2000, text.length())));

        String aiResponse = aiService.ask(validationPrompt).trim();
        boolean isValid = parseApprovalDecision(aiResponse);
        
        System.out.println("=== VALIDATION DEBUG ===");
        System.out.println("Title: " + title);
        System.out.println("Category: " + category);
        System.out.println("AI Response: " + aiResponse);
        System.out.println("AI Decision: " + isValid);
        
        String reason = extractValidationReason(aiResponse, isValid);
        
        System.out.println("Final isValid: " + isValid);
        System.out.println("Final reason: " + reason);
        System.out.println("=======================");

        // Generate chunks for preview
        List<String> chunkTexts = chunkingService.chunk(text);
        List<DocumentValidationResponse.ChunkPreview> chunks = chunkTexts.stream()
                .mapToInt(c -> c.length())
                .collect(
                    () -> new java.util.ArrayList<DocumentValidationResponse.ChunkPreview>(),
                    (list, len) -> {
                        int index = list.size();
                        String content = chunkTexts.get(index);
                        list.add(DocumentValidationResponse.ChunkPreview.builder()
                            .index(index)
                            .content(content)
                            .length(len)
                            .build());
                    },
                    (l1, l2) -> l1.addAll(l2)
                )
                .stream()
                .map(p -> DocumentValidationResponse.ChunkPreview.builder()
                        .index(chunkTexts.indexOf(p.getContent()))
                        .content(p.getContent())
                        .length(p.getLength())
                        .build())
                .toList();

        return DocumentValidationResponse.builder()
                .isValid(isValid)
                .message(isValid ? "Document approved" : "Document rejected")
                .reason(reason)
                .chunks(chunks)
                .rawText(text)
                .build();
    }

    private boolean parseApprovalDecision(String aiResponse) {
        if (aiResponse == null || aiResponse.isBlank()) {
            return false;
        }

        String cleaned = stripMarkdown(aiResponse);

        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("<decision>\\s*(APPROVED|REJECTED)\\s*</decision>",
                        java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(cleaned);

        if (m.find()) {
            return m.group(1).equalsIgnoreCase("APPROVED");
        }

        for (String line : cleaned.split("\\R")) {
            String t = line.trim().toUpperCase(Locale.ROOT);
            if (t.equals("APPROVED")) {
                return true;
            }
            if (t.equals("REJECTED")) {
                return false;
            }
        }

        return false;
    }

    private String extractValidationReason(String aiResponse, boolean isValid) {
        if (aiResponse == null || aiResponse.isBlank()) {
            return isValid ? "Approved" : "Rejected";
        }

        String cleaned = stripMarkdown(aiResponse);

        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("<reason>(.*?)</reason>",
                        java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.DOTALL)
                .matcher(cleaned);

        if (m.find()) {
            return m.group(1).trim();
        }

        for (String line : cleaned.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isBlank()) {
                continue;
            }
            String upper = trimmed.toUpperCase(Locale.ROOT);
            if (upper.equals("APPROVED") || upper.equals("REJECTED")) {
                continue;
            }
            return trimmed;
        }

        return isValid ? "Approved by AI relevance check" : "Rejected by AI relevance check";
    }

    private String stripMarkdown(String text) {
        return text
                .replaceAll("(?s)```[a-zA-Z]*\\n?(.*?)```", "$1")
                .replaceAll("`", "")
                .trim();
    }

    private boolean looksRelevantToTunisys(String text, String title, String category) {
        String normalized = (title + " " + category + " " + text)
                .toLowerCase(Locale.ROOT);

        String[] strongSignals = {
                "bank", "banking", "core banking", "finance", "financial",
                "digital transformation", "it transformation", "technology transformation",
                "information technology", "software", "architecture", "devops",
                "api", "project management", "agile", "scrum", "cybersecurity",
                "machine learning", "artificial intelligence", "ai", "data analytics"
        };

        for (String signal : strongSignals) {
            if (normalized.contains(signal)) {
                System.out.println("HEURISTIC: Found signal '" + signal + "' - APPROVED");
                return true;
            }
        }

        System.out.println("HEURISTIC: No signals found - REJECTED");
        return false;
    }
    /**
     * Save document with user-edited chunks.
     *
     * The dedup guardrail runs again here as a defense in depth:
     * extractAndPrepareDocument already rejected duplicates before the
     * chunk editor opened, but two admins could race the same upload
     * concurrently, so checking again at write time is cheap insurance.
     */
    @Transactional
    public DocumentResponse saveDocumentWithChunks(
            SaveDocumentWithChunksDTO dto,
            String username) throws IOException {

        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new RuntimeException("User not found: " + username);
        }

        DocumentCategory category = DocumentCategory.valueOf(dto.getCategory());

        String hash = sha256(dto.getRawText());
        Path filePath = dto.getFilePath() != null ? Paths.get(dto.getFilePath()) : null;
        rejectIfDuplicate(hash, filePath);

        Document document = Document.builder()
                .title(dto.getTitle())
                .filePath(dto.getFilePath())
                .fileType(dto.getFileType())
                .category(category)
                .rawText(dto.getRawText())
                .uploadedAt(Instant.now())
                .user(user)
                .contentHash(hash)
                .build();

        Document saved = documentRepository.save(document);

        // Save custom chunks provided by user
        createAndInsertCustomChunks(dto.getChunks(), saved);

        return toResponse(saved, dto.getChunks().size());
    }

    // ---------------------------------------------------------------
    // Archive operations
    // ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<DocumentResponse> getArchivedDocuments() {
        return documentRepository.findByIsArchivedTrueOrderByUploadedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Un-archive a document. The previous soft-delete sets isArchived=true;
     * this just flips it back. Chunks were never removed so retrieval
     * resumes immediately after restore.
     */
    @Transactional
    public DocumentResponse restoreDocument(Long id) {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + id));
        if (Boolean.FALSE.equals(document.getIsArchived())) {
            // Idempotent restore: already active.
            return toResponse(document);
        }
        document.setIsArchived(false);
        return toResponse(documentRepository.save(document));
    }

    /**
     * Permanently delete an archived document: file from disk, chunks
     * from DB, document row. Only allowed on archived docs so the
     * admin can't accidentally nuke an active record in one click.
     */
    @Transactional
    public void permanentlyDeleteDocument(Long id) throws IOException {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + id));
        if (!Boolean.TRUE.equals(document.getIsArchived())) {
            throw new IllegalArgumentException(
                    "Document " + id + " must be archived before permanent deletion. " +
                    "Archive it first via DELETE /documents/" + id + ".");
        }
        // Remove chunks (vector rows) explicitly so we don't rely on
        // JPA cascade — chunks are inserted via JdbcTemplate so the
        // cascade annotation alone isn't always honoured here.
        jdbcTemplate.update("DELETE FROM chunks WHERE document_id = ?", id);

        if (document.getFilePath() != null) {
            try {
                Files.deleteIfExists(Paths.get(document.getFilePath()));
            } catch (IOException e) {
                // Don't fail the whole operation if the file was already
                // gone — log and continue.
                System.err.println(
                        "permanentlyDeleteDocument: could not remove file " +
                        document.getFilePath() + ": " + e.getMessage());
            }
        }
        documentRepository.delete(document);
    }

    // ---------------------------------------------------------------
    // Hashing helpers
    // ---------------------------------------------------------------

    /**
     * SHA-256 of the extracted text, lowercase hex. We hash the *text*
     * not the file bytes so two PDFs that produce the same extracted
     * text (different metadata, re-export, etc.) are still flagged as
     * duplicates. Empty/null text returns null — no dedup constraint
     * applies to empty documents.
     */
    private static String sha256(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is mandated by every JDK — this is unreachable in
            // practice.
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /**
     * Throws DuplicateDocumentException if a document with the given
     * content hash already exists. When a {@code orphanFile} is
     * supplied, we delete it before throwing so we don't leave stray
     * uploads on disk after a rejected request.
     */
    private void rejectIfDuplicate(String hash, Path orphanFile) {
        if (hash == null) {
            return;
        }
        Optional<Document> existing = documentRepository.findFirstByContentHash(hash);
        if (existing.isPresent()) {
            if (orphanFile != null) {
                try {
                    Files.deleteIfExists(orphanFile);
                } catch (IOException ignore) {
                    // Swallow: failing to clean up the temp file should
                    // not mask the duplicate-detection signal.
                }
            }
            Document doc = existing.get();
            throw new DuplicateDocumentException(
                    doc.getId(),
                    doc.getTitle(),
                    Boolean.TRUE.equals(doc.getIsArchived()));
        }
    }

    /**
     * Create and insert custom chunks (from user-edited list)
     */
    private void createAndInsertCustomChunks(List<String> chunkTexts, Document document) {
        List<float[]> embeddings = embeddingService.embedAll(chunkTexts);

        for (int i = 0; i < chunkTexts.size(); i++) {
            Instant now = Instant.now();
            String vectorStr = toVectorString(embeddings.get(i));

            jdbcTemplate.update(
                    "INSERT INTO chunks (chunk_index, content, created_at, document_id, embedding) " +
                    "VALUES (?, ?, ?, ?, CAST(? AS vector))",
                    i, chunkTexts.get(i), java.sql.Timestamp.from(now), document.getId(), vectorStr
            );
        }
    }

    private int createAndInsertChunks(String text, Document document) {
        List<String> chunkTexts = chunkingService.chunk(text);
        List<float[]> embeddings = embeddingService.embedAll(chunkTexts);

        for (int i = 0; i < chunkTexts.size(); i++) {
            Instant now = Instant.now();
            String vectorStr = toVectorString(embeddings.get(i));

            jdbcTemplate.update(
                    "INSERT INTO chunks (chunk_index, content, created_at, document_id, embedding) " +
                    "VALUES (?, ?, ?, ?, CAST(? AS vector))",
                    i, chunkTexts.get(i), java.sql.Timestamp.from(now), document.getId(), vectorStr
            );
        }
        return chunkTexts.size();
    }

    private String toVectorString(float[] embedding) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(embedding[i]);
        }
        sb.append("]");
        return sb.toString();
    }

    private DocumentResponse toResponse(Document document) {
        return toResponse(document, document.getChunks() != null ? document.getChunks().size() : 0);
    }
    // In DocumentService
    public ResponseEntity<Resource> serveFile(Long id) throws IOException {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Document not found: " + id));

        Path filePath = Paths.get(document.getFilePath());
        Resource resource = new UrlResource(filePath.toUri());

        if (!resource.exists() || !resource.isReadable()) {
            throw new RuntimeException("File not found: " + filePath);
        }

        String contentType = document.getFileType() != null
                ? document.getFileType()
                : "application/octet-stream";

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }
        private DocumentResponse toResponse(Document document, int chunkCount) {
            return DocumentResponse.builder()
                    .id(document.getId())
                    .title(document.getTitle())
                    .fileType(document.getFileType())
                    .filePath(document.getFilePath() != null
                            ? "/documents/" + document.getId() + "/file"  // ← HTTP URL, not disk path
                            : null)
                    .category(document.getCategory())
                    .isArchived(document.getIsArchived())
                    .uploadedAt(document.getUploadedAt() != null ? document.getUploadedAt().toString() : null)
                    .chunkCount(chunkCount)
                    .hasRawText(document.getRawText() != null)
                    .build();
        }
}
