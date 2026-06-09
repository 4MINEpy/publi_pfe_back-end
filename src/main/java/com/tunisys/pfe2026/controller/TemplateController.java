package com.tunisys.pfe2026.controller;
import com.tunisys.pfe2026.dto.CreateTemplateDTO;
import com.tunisys.pfe2026.dto.TemplateResponse;
import com.tunisys.pfe2026.dto.UpdateTemplateDTO;
import com.tunisys.pfe2026.service.TemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/templates")
public class TemplateController {
    private final TemplateService templateService;
    @PreAuthorize("hasAuthority('ENGINEER')")
    @GetMapping
    public ResponseEntity<List<TemplateResponse>> getTemplates(Authentication authentication){
        return ResponseEntity.ok(templateService.getTemplates(authentication.getName()));

    }
    @PreAuthorize("hasAuthority('ENGINEER')")
    @PostMapping
    public ResponseEntity<TemplateResponse> createTemplate(@RequestBody CreateTemplateDTO dto, Authentication authentication){
        return ResponseEntity.ok(templateService.createTemplate(dto, authentication.getName(), false));
    }

    @PreAuthorize("hasAuthority('ENGINEER')")
    @PutMapping("/{id}")
    public ResponseEntity<TemplateResponse> updateTemplate(@PathVariable Long id,
                                                           @RequestBody UpdateTemplateDTO dto,
                                                           Authentication authentication) {
        return ResponseEntity.ok(templateService.updateTemplate(id, dto, authentication.getName()));
    }


    //ADMIN PART

    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/all")
    public ResponseEntity<List<TemplateResponse>> getAllTemplates() {
        return ResponseEntity.ok(templateService.getAllTemplates());
    }
    @PreAuthorize("hasAuthority('ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<TemplateResponse> getTemplateById(@PathVariable Long id) {
        return ResponseEntity.ok(templateService.getTemplateById(id));
    }
    @PreAuthorize("hasAuthority('ADMIN')")
    @PostMapping("/official")
    public ResponseEntity<TemplateResponse> createOfficialTemplate(@RequestBody CreateTemplateDTO dto, Authentication authentication) {
        return ResponseEntity.ok(templateService.createTemplate(dto, authentication.getName(), true));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @PutMapping("/admin/{id}")
    public ResponseEntity<TemplateResponse> updateTemplateAsAdmin(@PathVariable Long id,
                                                                  @RequestBody UpdateTemplateDTO dto,
                                                                  Authentication authentication) {
        return ResponseEntity.ok(templateService.updateTemplateAsAdmin(id, dto, authentication.getName()));
    }

    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('ENGINEER')")
    @PatchMapping("/{id}/archive")
    public ResponseEntity<Void> archiveTemplate(@PathVariable Long id, Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ADMIN".equals(authority.getAuthority()));
        templateService.archiveTemplate(id, authentication.getName(), isAdmin);
        return ResponseEntity.noContent().build();
    }
}
