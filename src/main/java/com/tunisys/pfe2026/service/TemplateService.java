package com.tunisys.pfe2026.service;

import com.tunisys.pfe2026.dto.CreateTemplateDTO;
import com.tunisys.pfe2026.dto.TemplateResponse;
import com.tunisys.pfe2026.dto.UpdateTemplateDTO;
import com.tunisys.pfe2026.entity.Template;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.event.TemplateModifiedByAdminEvent;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.TemplateRepository;
import com.tunisys.pfe2026.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TemplateService {
    private final TemplateRepository templateRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public TemplateResponse createTemplate(CreateTemplateDTO dto,String username, boolean isOfficial) {
        User user =userRepository.findByUsername(username);
        if(user!= null) {


            Template template = Template.builder()
                    .studyTemplates(new ArrayList<>())
                    .createdAt(Instant.now())
                    .description(dto.getDescription())
                    .isArchived(false)
                    .name(dto.getName())
                    .updatedAt(Instant.now())
                    .structure(dto.getStructure())
                    .shared(dto.getShared())
                    .user(user)
                    .isOfficial(isOfficial)
                    .build();
            Template saved = templateRepository.save(template);
            return toResponse(saved);
        }
        throw  new ResourceNotFoundException("user not found"+username);

    }
    @Transactional(readOnly = true)
    public List<TemplateResponse> getTemplates(String username) {
        User user = userRepository.findByUsername(username);
        if (user == null) throw new ResourceNotFoundException("User not found: " + username);

        List<Template> userTemplates = templateRepository.findByUserAndIsArchivedFalse(user);
        List<Template> sharedTemplates = templateRepository.findBySharedTrueAndIsArchivedFalse();

        // Merge without duplicates using id comparison
        List<Template> merged = new ArrayList<>(userTemplates);
        sharedTemplates.stream()
                .filter(t -> merged.stream().noneMatch(m -> m.getId().equals(t.getId())))
                .forEach(merged::add);

        return merged.stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TemplateResponse getTemplateById(Long id) {
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found with id: " + id));
        return toResponse(template);
    }

    @Transactional(readOnly = true)
    public List<TemplateResponse> getAllTemplates() {
        List<Template> templates = templateRepository.findByIsArchivedFalse();
        return templates.stream().map(this::toResponse).collect(Collectors.toList());
    }
    @Transactional
    public TemplateResponse updateTemplate(Long id, UpdateTemplateDTO dto, String username) {
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found with id: " + id));

        if (template.getUser() == null || !template.getUser().getUsername().equals(username)) {
            throw new AccessDeniedException("You do not have permission to update this template");
        }

        applyUpdates(template, dto);
        Template saved = templateRepository.save(template);
        return toResponse(saved);
    }

    @Transactional
    public TemplateResponse updateTemplateAsAdmin(Long id, UpdateTemplateDTO dto, String adminUsername) {
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found with id: " + id));

        applyUpdates(template, dto);
        Template saved = templateRepository.save(template);

        publishAdminTemplateChangeIfNotOwner(saved, adminUsername, TemplateModifiedByAdminEvent.Action.UPDATED);

        return toResponse(saved);
    }

    @Transactional
    public void archiveTemplate(Long id, String username, boolean isAdmin) {
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found with id: " + id));

        if (!isAdmin) {
            if (template.getUser() == null || !template.getUser().getUsername().equals(username)) {
                throw new AccessDeniedException("You do not have permission to archive this template");
            }
        }

        template.setArchived(true);
        template.setUpdatedAt(Instant.now());
        Template saved = templateRepository.save(template);

        if (isAdmin) {
            publishAdminTemplateChangeIfNotOwner(saved, username, TemplateModifiedByAdminEvent.Action.ARCHIVED);
        }
    }

    /**
     * Emit a notification event only when an admin touches a template belonging to a different user.
     * Admins editing their own templates (e.g. official ones they created) should not notify themselves.
     */
    private void publishAdminTemplateChangeIfNotOwner(Template template, String adminUsername,
                                                     TemplateModifiedByAdminEvent.Action action) {
        User owner = template.getUser();
        if (owner == null || owner.getUsername() == null) return;
        if (owner.getUsername().equals(adminUsername)) return;

        eventPublisher.publishEvent(new TemplateModifiedByAdminEvent(
                template.getId(),
                template.getName(),
                owner.getUsername(),
                adminUsername,
                action,
                Instant.now()
        ));
    }

    private void applyUpdates(Template template, UpdateTemplateDTO dto) {
        if (dto.getName() != null) template.setName(dto.getName());
        if (dto.getDescription() != null) template.setDescription(dto.getDescription());
        if (dto.getStructure() != null) template.setStructure(dto.getStructure());
        if (dto.getShared() != null) template.setShared(dto.getShared());
        template.setUpdatedAt(Instant.now());
    }

    private TemplateResponse toResponse(Template template) {
        return TemplateResponse.builder()
                .id(template.getId())
                .name(template.getName())
                .description(template.getDescription())
                .structure(template.getStructure())
                .shared(template.getShared() != null && template.getShared())
                .createdAt(template.getCreatedAt())
                .updatedAt(template.getUpdatedAt())
                .archived(template.isArchived())
                .createdBy(template.getUser() != null ? template.getUser().getUsername() : null)
                .official(template.isOfficial())
                .build();
    }
}
