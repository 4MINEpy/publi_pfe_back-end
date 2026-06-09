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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tunisys.pfe2026.dto.CommentResponse;
import com.tunisys.pfe2026.dto.CreateCommentDTO;
import com.tunisys.pfe2026.dto.UpdateCommentDTO;
import com.tunisys.pfe2026.service.CommentService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/studies/{studyId}/versions/{versionId}/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @PreAuthorize("hasAuthority('MANAGER')")
    @PostMapping
    public ResponseEntity<CommentResponse> createComment(
            @PathVariable Long studyId,
            @PathVariable Long versionId,
            @RequestBody CreateCommentDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        CommentResponse response = commentService.createComment(studyId, versionId, dto, username);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PreAuthorize("hasAnyAuthority('MANAGER','ENGINEER')")
    @GetMapping
    public ResponseEntity<List<CommentResponse>> getComments(
            @PathVariable Long studyId,
            @PathVariable Long versionId,
            @RequestParam(required = false) Long sectionSnapshotId,
            Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.ok(commentService.getComments(studyId, versionId, sectionSnapshotId, username));
    }

    @PreAuthorize("hasAuthority('MANAGER')")
    @PutMapping("/{commentId}")
    public ResponseEntity<CommentResponse> updateComment(
            @PathVariable Long studyId,
            @PathVariable Long versionId,
            @PathVariable Long commentId,
            @RequestBody UpdateCommentDTO dto,
            Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.ok(commentService.updateComment(studyId, versionId, commentId, dto, username));
    }

    @PreAuthorize("hasAuthority('MANAGER')")
    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable Long studyId,
            @PathVariable Long versionId,
            @PathVariable Long commentId,
            Authentication authentication) {
        String username = authentication.getName();
        commentService.deleteComment(studyId, versionId, commentId, username);
        return ResponseEntity.noContent().build();
    }
}