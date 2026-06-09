package com.tunisys.pfe2026.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tunisys.pfe2026.dto.SectionEditingEventType;
import com.tunisys.pfe2026.dto.SectionEditingMessage;
import com.tunisys.pfe2026.entity.Section;
import com.tunisys.pfe2026.entity.StudyMember;
import com.tunisys.pfe2026.entity.StudyMemberRole;
import com.tunisys.pfe2026.entity.StudyStatus;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.exception.SectionLockedException;
import com.tunisys.pfe2026.repository.SectionRepository;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SectionLockService {

    private final SectionRepository sectionRepository;
    private final UserRepository userRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final SimpMessagingTemplate messagingTemplate;

    private final Map<Long, String> liveContentBySectionId = new ConcurrentHashMap<>();

    @Value("${section.lock.timeout-ms:300000}")
    private long lockTimeoutMs;

    @Transactional
    public SectionEditingMessage lockSection(Long sectionId, String username) {
        if (sectionId == null) {
            throw new IllegalArgumentException("Section id is required");
        }

        Section section = getSectionForUpdate(sectionId);
        User user = requireUser(username);
        verifyEngineeringMembership(section, user);
        verifyStudyEditable(section);

        User currentLocker = section.getLockedBy();
        if (currentLocker != null && !username.equals(currentLocker.getUsername())) {
            throw new SectionLockedException(sectionId, currentLocker.getUsername());
        }

        section.setLockedBy(user);
        section.setLockedAt(Instant.now());
        sectionRepository.save(section);

        SectionEditingMessage message = new SectionEditingMessage(
                sectionId,
                username,
                section.getContent(),
                SectionEditingEventType.SECTION_LOCKED
        );
        broadcast(sectionId, message);
        return message;
    }

    @Transactional
    public SectionEditingMessage unlockSection(Long sectionId, String finalContent, String username) {
        if (sectionId == null) {
            throw new IllegalArgumentException("Section id is required");
        }

        Section section = getSectionForUpdate(sectionId);
        User user = requireUser(username);
        verifyEngineeringMembership(section, user);

        User currentLocker = section.getLockedBy();
        if (currentLocker == null) {
            return new SectionEditingMessage(sectionId, username, section.getContent(), SectionEditingEventType.SECTION_UNLOCKED);
        }

        if (!username.equals(currentLocker.getUsername())) {
            throw new AccessDeniedException("Only the locking user can unlock this section");
        }

        String contentToPersist = finalContent != null ? finalContent : liveContentBySectionId.get(sectionId);
        if (contentToPersist != null) {
            section.setContent(contentToPersist);
            section.setUpdatedAt(Instant.now());
        }

        section.setLockedBy(null);
        section.setLockedAt(null);
        sectionRepository.save(section);
        liveContentBySectionId.remove(sectionId);

        SectionEditingMessage message = new SectionEditingMessage(
                sectionId,
                username,
                section.getContent(),
                SectionEditingEventType.SECTION_UNLOCKED
        );
        broadcast(sectionId, message);
        return message;
    }

    @Transactional
    public SectionEditingMessage broadcastContentUpdate(Long sectionId, String content, String username) {
        if (sectionId == null) {
            throw new IllegalArgumentException("Section id is required");
        }

        Section section = getSectionForUpdate(sectionId);
        User user = requireUser(username);
        verifyEngineeringMembership(section, user);

        User currentLocker = section.getLockedBy();
        if (currentLocker == null || !username.equals(currentLocker.getUsername())) {
            throw new AccessDeniedException("You do not hold the lock for this section");
        }

        String safeContent = content == null ? "" : content;
        section.setLockedAt(Instant.now());
        sectionRepository.save(section);
        liveContentBySectionId.put(sectionId, safeContent);

        SectionEditingMessage message = new SectionEditingMessage(
                sectionId,
                username,
                safeContent,
                SectionEditingEventType.CONTENT_UPDATE
        );
        broadcast(sectionId, message);
        return message;
    }

    /**
     * Returns the distinct usernames currently holding a lock on any section of the given study.
     * Used by the editor topbar to show "who's editing now" avatars.
     */
    @Transactional(readOnly = true)
    public List<String> getActiveCollaborators(Long studyId) {
        if (studyId == null) {
            return List.of();
        }
        return sectionRepository.findByStudyIdAndLockedByIsNotNull(studyId).stream()
                .map(s -> s.getLockedBy() != null ? s.getLockedBy().getUsername() : null)
                .filter(u -> u != null && !u.isBlank())
                .distinct()
                .toList();
    }

    @Transactional
    public void releaseLocksForUser(String username) {
        if (username == null || username.isBlank()) {
            return;
        }

        List<Section> lockedSections = sectionRepository.findByLockedByUsername(username);
        for (Section section : lockedSections) {
            releaseLock(section, username);
        }
    }

    @Scheduled(fixedDelayString = "${section.lock.cleanup-delay-ms:60000}")
    @Transactional
    public void releaseStaleLocks() {
        Instant threshold = Instant.now().minusMillis(lockTimeoutMs);
        List<Section> staleLocks = sectionRepository.findByLockedByIsNotNullAndLockedAtBefore(threshold);
        for (Section section : staleLocks) {
            User lockedBy = section.getLockedBy();
            if (lockedBy != null && lockedBy.getUsername() != null) {
                releaseLock(section, lockedBy.getUsername());
            }
        }
    }

    private void releaseLock(Section section, String lockedByUsername) {
        Long sectionId = section.getId();
        String cachedContent = liveContentBySectionId.get(sectionId);
        if (cachedContent != null) {
            section.setContent(cachedContent);
            section.setUpdatedAt(Instant.now());
        }

        section.setLockedBy(null);
        section.setLockedAt(null);
        sectionRepository.save(section);
        liveContentBySectionId.remove(sectionId);

        broadcast(sectionId, new SectionEditingMessage(
                sectionId,
                lockedByUsername,
                section.getContent(),
                SectionEditingEventType.SECTION_UNLOCKED
        ));
    }

    private void broadcast(Long sectionId, SectionEditingMessage message) {
        messagingTemplate.convertAndSend("/topic/section/" + sectionId, message);
    }

    private Section getSectionForUpdate(Long sectionId) {
        return sectionRepository.findByIdForUpdate(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found with id: " + sectionId));
    }

    private User requireUser(String username) {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }
        return user;
    }

    private void verifyEngineeringMembership(Section section, User user) {
        StudyMember membership = studyMemberRepository
                .findFirstByStudyIdAndUserId(section.getStudy().getId(), user.getId())
                .orElseThrow(() -> new AccessDeniedException("You are not a member of this study"));

        if (membership.getRole() != StudyMemberRole.ENGINEER) {
            throw new AccessDeniedException("Only engineers can edit sections in real time");
        }
    }

    private void verifyStudyEditable(Section section) {
        StudyStatus status = section.getStudy().getStatus();
        if (status == StudyStatus.COMPLETED || status == StudyStatus.APPROVED) {
            throw new AccessDeniedException(
                    "This study has been approved and is now read-only — no further edits are allowed.");
        }
    }
}