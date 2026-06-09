package com.tunisys.pfe2026.listener;

import java.security.Principal;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import com.tunisys.pfe2026.service.SectionLockService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class SectionEditingDisconnectListener {

    private final SectionLockService sectionLockService;

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        Principal principal = event.getUser();
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            return;
        }

        sectionLockService.releaseLocksForUser(principal.getName());
    }
}