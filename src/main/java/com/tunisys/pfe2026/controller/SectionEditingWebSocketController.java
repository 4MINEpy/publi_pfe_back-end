package com.tunisys.pfe2026.controller;

import java.security.Principal;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import com.tunisys.pfe2026.dto.SectionEditingEventType;
import com.tunisys.pfe2026.dto.SectionEditingMessage;
import com.tunisys.pfe2026.dto.SectionLockRequest;
import com.tunisys.pfe2026.dto.SectionUnlockRequest;
import com.tunisys.pfe2026.dto.SectionUpdateRequest;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.SectionLockedException;
import com.tunisys.pfe2026.service.SectionLockService;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class SectionEditingWebSocketController {

    private final SectionLockService sectionLockService;
    private final SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/section.lock")
    public void lockSection(SectionLockRequest request, Principal principal) {
        String username = requireUsername(principal);
        try {
            sectionLockService.lockSection(request.sectionId(), username);
        } catch (SectionLockedException ex) {
            messagingTemplate.convertAndSendToUser(
                    username,
                    "/queue/section-lock-status",
                    new SectionEditingMessage(
                            ex.getSectionId(),
                            ex.getLockedByUsername(),
                            null,
                            SectionEditingEventType.SECTION_LOCKED
                    )
            );
        }
    }

    @MessageMapping("/section.unlock")
    public void unlockSection(SectionUnlockRequest request, Principal principal) {
        String username = requireUsername(principal);
        sectionLockService.unlockSection(request.sectionId(), request.content(), username);
    }

    @MessageMapping("/section.update")
    public void broadcastContentUpdate(SectionUpdateRequest request, Principal principal) {
        String username = requireUsername(principal);
        sectionLockService.broadcastContentUpdate(request.sectionId(), request.content(), username);
    }

    private String requireUsername(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new AccessDeniedException("WebSocket authentication is required");
        }
        return principal.getName();
    }
}