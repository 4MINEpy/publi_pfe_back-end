package com.tunisys.pfe2026.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import com.tunisys.pfe2026.dto.AiRequest;
import com.tunisys.pfe2026.dto.SuggestSectionsRequest;
import com.tunisys.pfe2026.dto.SuggestedSection;
import com.tunisys.pfe2026.service.AiService;

import org.springframework.web.bind.annotation.RequestBody;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {


    private final AiService aiService;

    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping("/ask")
    public String ask(@RequestBody AiRequest request) {
        return aiService.ask(request.getPrompt());
    }

    @PreAuthorize("hasAuthority('ENGINEER') or hasAuthority('ADMIN')")
    @PostMapping("/suggest-template-sections")
    public List<SuggestedSection> suggestTemplateSections(@RequestBody SuggestSectionsRequest request) {
        return aiService.suggestTemplateSections(
                request.getName(),
                request.getDescription(),
                request.getExistingSectionTitles());
    }
}
