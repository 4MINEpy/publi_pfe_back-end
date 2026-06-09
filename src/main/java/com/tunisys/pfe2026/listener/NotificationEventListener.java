package com.tunisys.pfe2026.listener;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.tunisys.pfe2026.dto.NotificationMessageDTO;
import com.tunisys.pfe2026.entity.Notification;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.StudyMember;
import com.tunisys.pfe2026.entity.Template;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.entity.UserRole;
import com.tunisys.pfe2026.event.ManagerCommentCreatedEvent;
import com.tunisys.pfe2026.event.StudyReviewDecisionEvent;
import com.tunisys.pfe2026.event.StudySubmittedEvent;
import com.tunisys.pfe2026.event.TemplateModifiedByAdminEvent;
import com.tunisys.pfe2026.repository.NotificationRepository;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyRepository;
import com.tunisys.pfe2026.repository.TemplateRepository;
import com.tunisys.pfe2026.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final StudyRepository studyRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final NotificationRepository notificationRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final TemplateRepository templateRepository;
    private final UserRepository userRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onStudySubmitted(StudySubmittedEvent event) {
        Study study = studyRepository.findById(event.studyId()).orElse(null);
        if (study == null) {
            return;
        }

        List<StudyMember> members = studyMemberRepository.findByStudyId(event.studyId());
        Set<User> managerRecipients = members.stream()
                .map(StudyMember::getUser)
                .filter(user -> user != null && user.getUsername() != null)
                .filter(this::isGlobalManager)
                .collect(Collectors.toSet());

        for (User manager : managerRecipients) {
            String message = "Study '" + event.studyTitle() + "' was submitted for review by " + event.submittedByUsername() + ".";
            Notification notification = notificationRepository.save(Notification.builder()
                    .message(message)
                    .isRead(false)
                    .type("INFO")
                    .user(manager)
                    .study(study)
                    .build());

            messagingTemplate.convertAndSendToUser(
                    manager.getUsername(),
                    "/queue/notifications",
                    NotificationMessageDTO.from(notification)
            );
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onManagerCommentCreated(ManagerCommentCreatedEvent event) {
        Study study = studyRepository.findById(event.studyId()).orElse(null);
        if (study == null) {
            return;
        }

        List<StudyMember> members = studyMemberRepository.findByStudyId(event.studyId());
        Set<User> engineerRecipients = members.stream()
                .map(StudyMember::getUser)
                .filter(user -> user != null && user.getUsername() != null)
                .filter(this::isGlobalEngineer)
                .collect(Collectors.toSet());

        for (User engineer : engineerRecipients) {
            String message = "Manager " + event.managerUsername() + " commented on study '" + event.studyTitle()
                    + "' (version " + event.versionId() + ", section " + event.sectionSnapshotId() + ").";
            Notification notification = notificationRepository.save(Notification.builder()
                    .message(message)
                    .isRead(false)
                    .type("COMMENT")
                    .user(engineer)
                    .study(study)
                    .build());

            messagingTemplate.convertAndSendToUser(
                    engineer.getUsername(),
                    "/queue/notifications",
                    NotificationMessageDTO.from(notification)
            );
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onStudyReviewDecision(StudyReviewDecisionEvent event) {
        Study study = studyRepository.findById(event.studyId()).orElse(null);
        if (study == null) {
            return;
        }

        List<StudyMember> members = studyMemberRepository.findByStudyId(event.studyId());
        Set<User> engineerRecipients = members.stream()
                .map(StudyMember::getUser)
                .filter(user -> user != null && user.getUsername() != null)
                .filter(this::isGlobalEngineer)
                .collect(Collectors.toSet());

        for (User engineer : engineerRecipients) {
            String message;
            String type;
            if (event.decision() == com.tunisys.pfe2026.entity.StudyStatus.APPROVED
                    || event.decision() == com.tunisys.pfe2026.entity.StudyStatus.COMPLETED) {
                message = "Study '" + event.studyTitle() + "' was approved by manager " + event.managerUsername() + ".";
                type = "REVIEW_APPROVED";
            } else {
                message = "Study '" + event.studyTitle() + "' was rejected by manager " + event.managerUsername()
                        + ". Reason: " + event.reason();
                type = "REVIEW_REJECTED";
            }

            Notification notification = notificationRepository.save(Notification.builder()
                    .message(message)
                    .isRead(false)
                    .type(type)
                    .user(engineer)
                    .study(study)
                    .build());

            messagingTemplate.convertAndSendToUser(
                    engineer.getUsername(),
                    "/queue/notifications",
                    NotificationMessageDTO.from(notification)
            );
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onTemplateModifiedByAdmin(TemplateModifiedByAdminEvent event) {
        User owner = userRepository.findByUsername(event.ownerUsername());
        if (owner == null) {
            return;
        }
        Template template = templateRepository.findById(event.templateId()).orElse(null);

        String verb = event.action() == TemplateModifiedByAdminEvent.Action.ARCHIVED
                ? "archived"
                : "updated";
        String message = "Admin " + event.adminUsername() + " " + verb + " your template '"
                + event.templateName() + "'.";
        String type = event.action() == TemplateModifiedByAdminEvent.Action.ARCHIVED
                ? "TEMPLATE_ARCHIVED"
                : "TEMPLATE_UPDATED";

        Notification notification = notificationRepository.save(Notification.builder()
                .message(message)
                .isRead(false)
                .type(type)
                .user(owner)
                .template(template)
                .build());

        messagingTemplate.convertAndSendToUser(
                owner.getUsername(),
                "/queue/notifications",
                NotificationMessageDTO.from(notification)
        );
    }

    private boolean isGlobalManager(User user) {
        return user.getRoles() != null && user.getRoles().contains(UserRole.MANAGER);
    }

    private boolean isGlobalEngineer(User user) {
        return user.getRoles() != null && user.getRoles().contains(UserRole.ENGINEER);
    }
}
