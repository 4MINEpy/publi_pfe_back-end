package com.tunisys.pfe2026.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tunisys.pfe2026.dto.RagRequest;
import com.tunisys.pfe2026.exception.SectionsOutOfContextException;
import com.tunisys.pfe2026.service.RagService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class RagController {

    private final RagService ragService;

    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping("/ai/rag")
    public ResponseEntity<Map<String, Object>> ask(@RequestBody RagRequest request) {
        if (request == null || request.getQuestion() == null || request.getQuestion().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "question is required"));
        }

        try {
            String answer = ragService.ask(
                    request.getQuestion(),
                    request.getCategory(),
                    request.getSections(),
                    request.getProjectContext(),
                    5);
            return ResponseEntity.ok(Map.of("answer", answer));
        } catch (SectionsOutOfContextException ex) {
            // 422 is the right status here: request was well-formed, but its content
            // can't be processed because the topic or some sections fall outside the
            // project scope. The reason field lets the UI pick the right copy.
            boolean projectScope = ex.getReason()
                    == SectionsOutOfContextException.Reason.PROJECT_OUT_OF_SCOPE;
            String message = projectScope
                    ? "The requested study cannot be generated because the project topic is not "
                            + "related to the project's knowledge base."
                    : "The requested study cannot be generated because some sections are not "
                            + "related to the project's knowledge base.";
            return ResponseEntity.status(422).body(Map.of(
                    "error", "sections_out_of_context",
                    "reason", ex.getReason().name(),
                    "message", message,
                    "outOfContextSections", ex.getOutOfContextSections(),
                    "threshold", ex.getThreshold()));
        }
    }
}
