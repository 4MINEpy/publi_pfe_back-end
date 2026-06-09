package com.tunisys.pfe2026.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tunisys.pfe2026.dto.AddStudyMembersRequest;
import com.tunisys.pfe2026.dto.StudyMemberResponse;
import com.tunisys.pfe2026.dto.UserSummaryResponse;
import com.tunisys.pfe2026.service.StudyMemberService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/studies")
@RequiredArgsConstructor
public class StudyMemberController {

    private final StudyMemberService studyMemberService;

    /**
     * Add members (bulk) to a study. Only the study owner can do this.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping("/{studyId}/members")
    public ResponseEntity<List<StudyMemberResponse>> addMembers(
            @PathVariable Long studyId,
            @RequestBody @Valid AddStudyMembersRequest request,
            Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(studyMemberService.addMembers(studyId, request, username));
    }

    /**
     * Get all members of a study.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping("/{studyId}/members")
    public ResponseEntity<List<StudyMemberResponse>> getMembers(
            @PathVariable Long studyId) {
        return ResponseEntity.ok(studyMemberService.getMembers(studyId));
    }

    /**
     * Search users by username for the member picker.
     * No param = returns all users.
     */
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping("/users/search")
    public ResponseEntity<List<UserSummaryResponse>> searchUsers(
            @RequestParam(required = false) String username) {
        return ResponseEntity.ok(studyMemberService.searchUsers(username));
    }
}