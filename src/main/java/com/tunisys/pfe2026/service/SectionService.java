package com.tunisys.pfe2026.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.difflib.DiffUtils;
import com.github.difflib.patch.AbstractDelta;
import com.github.difflib.patch.Patch;
import com.tunisys.pfe2026.dto.CreateSectionDTO;
import com.tunisys.pfe2026.dto.DiffChunk;
import com.tunisys.pfe2026.dto.SectionEditResponse;
import com.tunisys.pfe2026.dto.SectionResponse;
import com.tunisys.pfe2026.dto.UpdateSectionDTO;
import com.tunisys.pfe2026.dto.WordDiff;
import com.tunisys.pfe2026.entity.Section;
import com.tunisys.pfe2026.entity.SectionEdit;
import com.tunisys.pfe2026.entity.SectionDiagram;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.StudyVersion;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.SectionDiagramRepository;
import com.tunisys.pfe2026.repository.SectionEditRepository;
import com.tunisys.pfe2026.repository.SectionRepository;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyRepository;
import com.tunisys.pfe2026.repository.StudyVersionRepository;
import com.tunisys.pfe2026.repository.UserRepository;

@Service
public class SectionService {

    private final SectionRepository sectionRepository;
    private final StudyRepository studyRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final UserRepository userRepository;
    private final StudyService studyService;
    private final StudyVersionRepository studyVersionRepository;
    private final SectionEditRepository sectionEditRepository;
    private final SectionDiagramRepository sectionDiagramRepository;

    @Value("${app.diagrams.upload-dir}")
    private String uploadDir;

    public SectionService(
            SectionRepository sectionRepository,
            StudyRepository studyRepository,
            StudyMemberRepository studyMemberRepository,
            UserRepository userRepository,
            @Lazy StudyService studyService,
            StudyVersionRepository studyVersionRepository,
            SectionEditRepository sectionEditRepository,
            SectionDiagramRepository sectionDiagramRepository) {
        this.sectionRepository = sectionRepository;
        this.studyRepository = studyRepository;
        this.studyMemberRepository = studyMemberRepository;
        this.userRepository = userRepository;
        this.studyService = studyService;
        this.studyVersionRepository = studyVersionRepository;
        this.sectionEditRepository = sectionEditRepository;
        this.sectionDiagramRepository = sectionDiagramRepository;
    }

    @Transactional
    public SectionResponse addSection(Long studyId, CreateSectionDTO dto, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);
        studyService.verifyStudyEditable(study);

        Section section = Section.builder()
                .title(dto.getTitle())
                .content(dto.getContent())
                .orderNumber(dto.getOrderNumber())
                .templateName(dto.getTemplateName())
                .isGeneratedByAI(dto.getIsGeneratedByAI() != null && dto.getIsGeneratedByAI())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .study(study)
                .build();

        Section saved = sectionRepository.save(section);
        
        // Update the draft snapshot
        studyService.updateDraftSnapshot(studyId);
        
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SectionResponse> getSectionsByStudy(Long studyId, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);

        return sectionRepository.findByStudyIdOrderByOrderNumberAsc(studyId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public SectionResponse getSectionById(Long sectionId, String username) {
        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found with id: " + sectionId));
        verifyOwnershipOrMembership(section.getStudy(), username);
        return toResponse(section);
    }

    @Transactional
    public SectionResponse updateSection(Long sectionId, UpdateSectionDTO dto, String username) {
        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found with id: " + sectionId));
        verifyOwnershipOrMembership(section.getStudy(), username);
        studyService.verifyStudyEditable(section.getStudy());

        // Compute diff and create SectionEdit if content changed
        if (dto.getContent() != null && !dto.getContent().equals(section.getContent())) {
            String previousContent = section.getContent() != null ? section.getContent() : "";
            String newContent = dto.getContent();
            
            List<DiffChunk> diffChunks = computeDiff(previousContent, newContent);
            
            // Get current draft version
            StudyVersion draftVersion = studyVersionRepository.findDraftByStudyId(section.getStudy().getId())
                    .orElse(null);
            
            if (draftVersion != null) {
                User user = userRepository.findByUsername(username);
                
                SectionEdit sectionEdit = SectionEdit.builder()
                        .section(section)
                        .version(draftVersion)
                        .editedBy(user)
                        .diff(diffChunks)
                        .editedAt(Instant.now())
                        .build();
                
                sectionEditRepository.save(sectionEdit);
            }
        }

        if (dto.getTitle() != null) section.setTitle(dto.getTitle());
        if (dto.getContent() != null) section.setContent(dto.getContent());
        if (dto.getOrderNumber() != null) section.setOrderNumber(dto.getOrderNumber());
        section.setUpdatedAt(Instant.now());

        Section saved = sectionRepository.save(section);
        
        // Update the draft snapshot
        studyService.updateDraftSnapshot(section.getStudy().getId());
        
        return toResponse(saved);
    }

    @Transactional
    public void deleteSection(Long sectionId, String username) {
        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found with id: " + sectionId));
        verifyOwnershipOrMembership(section.getStudy(), username);
        studyService.verifyStudyEditable(section.getStudy());
        
        Long studyId = section.getStudy().getId();
        sectionRepository.delete(section);
        
        // Update the draft snapshot
        studyService.updateDraftSnapshot(studyId);
    }

    @Transactional
    public SectionDiagram saveDiagramImage(Long sectionId, Long diagramId, String base64Image, String username) {
        SectionDiagram diagram = sectionDiagramRepository.findById(diagramId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagram not found: " + diagramId));

        if (!diagram.getSection().getId().equals(sectionId)) {
            throw new ResourceNotFoundException("Diagram does not belong to section: " + sectionId);
        }

        verifyOwnershipOrMembership(diagram.getSection().getStudy(), username);
        studyService.verifyStudyEditable(diagram.getSection().getStudy());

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
            return sectionDiagramRepository.save(diagram);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save diagram image", e);
        }
    }

    private void verifyOwnershipOrMembership(Study study, String username) {
        if (study.getUser().getUsername().equals(username)) {
            return;
        }

        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }

        boolean isMember = studyMemberRepository.existsByStudyIdAndUserId(study.getId(), user.getId());
        if (!isMember) {
            throw new AccessDeniedException("You do not have permission to access this study's sections");
        }
    }

    private SectionResponse toResponse(Section section) {
        return SectionResponse.builder()
                .id(section.getId())
                .title(section.getTitle())
                .content(section.getContent())
                .orderNumber(section.getOrderNumber())
                .templateName(section.getTemplateName())
                .studyId(section.getStudy().getId())
                .isGeneratedByAI(section.isGeneratedByAI())
                .createdAt(section.getCreatedAt() != null ? section.getCreatedAt().toString() : null)
                .updatedAt(section.getUpdatedAt() != null ? section.getUpdatedAt().toString() : null)
                .build();
    }

    // ==================== DIFF COMPUTATION ====================

    private List<DiffChunk> computeDiff(String previousContent, String newContent) {
        List<String> previousLines = splitIntoLines(previousContent);
        List<String> newLines = splitIntoLines(newContent);
        
        Patch<String> patch = DiffUtils.diff(previousLines, newLines);
        List<DiffChunk> chunks = new ArrayList<>();
        
        int lineNumber = 1;
        int prevIndex = 0;
        
        for (AbstractDelta<String> delta : patch.getDeltas()) {
            // Add EQUAL chunks for lines before this delta
            while (prevIndex < delta.getSource().getPosition()) {
                chunks.add(new DiffChunk("EQUAL", previousLines.get(prevIndex), lineNumber, Collections.emptyList()));
                lineNumber++;
                prevIndex++;
            }
            
            // Process the delta based on type
            switch (delta.getType()) {
                case DELETE:
                    for (String line : delta.getSource().getLines()) {
                        List<WordDiff> wordDiffs = computeWordDiff(line, "");
                        chunks.add(new DiffChunk("DELETE", line, lineNumber, wordDiffs));
                        lineNumber++;
                    }
                    prevIndex += delta.getSource().size();
                    break;
                    
                case INSERT:
                    for (String line : delta.getTarget().getLines()) {
                        List<WordDiff> wordDiffs = computeWordDiff("", line);
                        chunks.add(new DiffChunk("INSERT", line, lineNumber, wordDiffs));
                        lineNumber++;
                    }
                    break;
                    
                case CHANGE:
                    // For CHANGE: pair up old and new lines with the SAME line number
                    List<String> sourceLines = delta.getSource().getLines();
                    List<String> targetLines = delta.getTarget().getLines();
                    int maxPairs = Math.max(sourceLines.size(), targetLines.size());
                    
                    for (int i = 0; i < maxPairs; i++) {
                        int currentLineNumber = lineNumber + i;
                        
                        String sourceLine = i < sourceLines.size() ? sourceLines.get(i) : null;
                        String targetLine = i < targetLines.size() ? targetLines.get(i) : null;
                        
                        // Compute word diff between the paired lines
                        List<WordDiff> wordDiffs = computeWordDiff(
                            sourceLine != null ? sourceLine : "", 
                            targetLine != null ? targetLine : ""
                        );
                        
                        // Add DELETE chunk for old line (if exists)
                        if (sourceLine != null) {
                            chunks.add(new DiffChunk("DELETE", sourceLine, currentLineNumber, wordDiffs));
                        }
                        
                        // Add INSERT chunk for new line with SAME line number (if exists)
                        if (targetLine != null) {
                            chunks.add(new DiffChunk("INSERT", targetLine, currentLineNumber, wordDiffs));
                        }
                    }
                    
                    lineNumber += maxPairs;
                    prevIndex += sourceLines.size();
                    break;
                    
                default:
                    break;
            }
        }
        
        // Add remaining EQUAL lines
        while (prevIndex < previousLines.size()) {
            chunks.add(new DiffChunk("EQUAL", previousLines.get(prevIndex), lineNumber, Collections.emptyList()));
            lineNumber++;
            prevIndex++;
        }
        
        return chunks;
    }

    private List<WordDiff> computeWordDiff(String oldLine, String newLine) {
        List<String> oldWords = splitIntoWords(oldLine);
        List<String> newWords = splitIntoWords(newLine);
        
        Patch<String> patch = DiffUtils.diff(oldWords, newWords);
        List<WordDiff> wordDiffs = new ArrayList<>();
        
        int prevIndex = 0;
        
        for (AbstractDelta<String> delta : patch.getDeltas()) {
            // Add EQUAL words before this delta
            while (prevIndex < delta.getSource().getPosition()) {
                wordDiffs.add(new WordDiff("EQUAL", oldWords.get(prevIndex)));
                prevIndex++;
            }
            
            switch (delta.getType()) {
                case DELETE:
                    for (String word : delta.getSource().getLines()) {
                        wordDiffs.add(new WordDiff("DELETE", word));
                    }
                    prevIndex += delta.getSource().size();
                    break;
                    
                case INSERT:
                    for (String word : delta.getTarget().getLines()) {
                        wordDiffs.add(new WordDiff("INSERT", word));
                    }
                    break;
                    
                case CHANGE:
                    for (String word : delta.getSource().getLines()) {
                        wordDiffs.add(new WordDiff("DELETE", word));
                    }
                    for (String word : delta.getTarget().getLines()) {
                        wordDiffs.add(new WordDiff("INSERT", word));
                    }
                    prevIndex += delta.getSource().size();
                    break;
                    
                default:
                    break;
            }
        }
        
        // Add remaining EQUAL words
        while (prevIndex < oldWords.size()) {
            wordDiffs.add(new WordDiff("EQUAL", oldWords.get(prevIndex)));
            prevIndex++;
        }
        
        return wordDiffs;
    }

    /**
     * Splits HTML content into logical "lines" based on block-level elements.
     * Each paragraph, heading, or list item becomes a separate line for diffing.
     */
    private List<String> splitIntoLines(String content) {
        if (content == null || content.isEmpty()) {
            return Collections.emptyList();
        }
        
        // Split by closing block-level tags, keeping the tag with the content
        // This treats each <p>...</p>, <h1>...</h1>, <li>...</li> etc. as a "line"
        String[] blockTags = {"</p>", "</h1>", "</h2>", "</h3>", "</h4>", "</h5>", "</h6>", 
                              "</li>", "</div>", "</blockquote>", "</pre>"};
        
        List<String> lines = new ArrayList<>();
        String remaining = content;
        
        while (!remaining.isEmpty()) {
            int earliestIdx = -1;
            String earliestTag = null;
            
            // Find the earliest closing block tag
            for (String tag : blockTags) {
                int idx = remaining.indexOf(tag);
                if (idx != -1 && (earliestIdx == -1 || idx < earliestIdx)) {
                    earliestIdx = idx;
                    earliestTag = tag;
                }
            }
            
            if (earliestIdx != -1) {
                // Extract up to and including the closing tag
                String line = remaining.substring(0, earliestIdx + earliestTag.length()).trim();
                if (!line.isEmpty()) {
                    lines.add(line);
                }
                remaining = remaining.substring(earliestIdx + earliestTag.length());
            } else {
                // No more block tags, add remainder if not empty
                String trimmed = remaining.trim();
                if (!trimmed.isEmpty()) {
                    lines.add(trimmed);
                }
                break;
            }
        }
        
        // If no lines were extracted (no block tags), treat the whole content as one line
        if (lines.isEmpty() && !content.trim().isEmpty()) {
            lines.add(content.trim());
        }
        
        return lines;
    }

    /**
     * Splits a line into words, handling HTML entities like &nbsp;
     */
    private List<String> splitIntoWords(String line) {
        if (line == null || line.isEmpty()) {
            return Collections.emptyList();
        }
        
        // Replace &nbsp; with regular space, then split
        String normalized = line.replace("&nbsp;", " ");
        
        // Split by whitespace, but also keep HTML tags together
        // This regex splits on spaces but preserves HTML tags as units
        List<String> words = new ArrayList<>();
        StringBuilder currentWord = new StringBuilder();
        boolean inTag = false;
        
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            
            if (c == '<') {
                inTag = true;
                currentWord.append(c);
            } else if (c == '>') {
                inTag = false;
                currentWord.append(c);
            } else if (Character.isWhitespace(c) && !inTag) {
                // End of word
                if (currentWord.length() > 0) {
                    words.add(currentWord.toString());
                    currentWord = new StringBuilder();
                }
            } else {
                currentWord.append(c);
            }
        }
        
        // Add last word
        if (currentWord.length() > 0) {
            words.add(currentWord.toString());
        }
        
        return words;
    }

    // ==================== SECTION EDIT QUERY METHODS ====================

    @Transactional(readOnly = true)
    public List<SectionEditResponse> getDraftEditsByStudy(Long studyId, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);
        
        List<SectionEdit> edits = sectionEditRepository.findAllDraftEditsByStudyId(studyId);
        return edits.stream().map(this::toSectionEditResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<SectionEditResponse> getDraftEditsBySection(Long studyId, Long sectionId, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);
        
        Section section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found with id: " + sectionId));
        
        if (!section.getStudy().getId().equals(studyId)) {
            throw new AccessDeniedException("Section does not belong to the specified study");
        }
        
        List<SectionEdit> edits = sectionEditRepository.findDraftEditsBySectionId(sectionId);
        return edits.stream().map(this::toSectionEditResponse).collect(Collectors.toList());
    }

    private SectionEditResponse toSectionEditResponse(SectionEdit edit) {
        String versionNumber = edit.getVersion().getMajorVersion() + "." + edit.getVersion().getMinorVersion();
        if (edit.getVersion().isDraft()) {
            versionNumber += " (DRAFT)";
        }
        
        return SectionEditResponse.builder()
                .id(edit.getId())
                .sectionId(edit.getSection().getId())
                .sectionTitle(edit.getSection().getTitle())
                .versionId(edit.getVersion().getId())
                .versionNumber(versionNumber)
                .editedById(edit.getEditedBy().getId())
                .editedByUsername(edit.getEditedBy().getUsername())
                .diff(edit.getDiff())
                .editedAt(edit.getEditedAt() != null ? edit.getEditedAt().toString() : null)
                .build();
    }
}
