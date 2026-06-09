package com.tunisys.pfe2026.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.tunisys.pfe2026.dto.AddStudyMembersRequest;
import com.tunisys.pfe2026.dto.StudyMemberResponse;
import com.tunisys.pfe2026.dto.UserSummaryResponse;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.StudyMember;
import com.tunisys.pfe2026.entity.StudyMemberRole;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.entity.UserRole;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyRepository;
import com.tunisys.pfe2026.repository.UserRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class StudyMemberService {

    private final StudyMemberRepository studyMemberRepository;
    private final UserRepository userRepository;
    private final StudyRepository studyRepository;

    public List<StudyMemberResponse> addMembers(Long studyId,AddStudyMembersRequest request, String username) {
        Study study = studyRepository.findById(studyId)
            .orElseThrow(() -> new RuntimeException("Study not found"));

        User currentUser = userRepository.findByUsername(username);
        if (currentUser == null) {
            throw new RuntimeException("User not found");
        };

        if(!study.getUser().getId().equals(currentUser.getId())){
            throw new RuntimeException("Only the study owner can add members");
        }
        boolean hasManager = request.members().stream()
            .anyMatch(m -> m.role() == StudyMemberRole.MANAGER);
        if(!hasManager){
            throw new RuntimeException("At least one manager must be assigned");    
        }
        User addedBy = userRepository.findById(currentUser.getId())
            .orElseThrow(() -> new RuntimeException("Current user not found"));

        List<StudyMember> toSave = new ArrayList<>();

        for (AddStudyMembersRequest.StudyMemberEntry entry : request.members()) {
            // skip if already a member
            if (studyMemberRepository.existsByStudyIdAndUserId(studyId, entry.userId())) {
                continue;
            }
            // skip if trying to add the owner himself
            if (entry.userId().equals(currentUser.getId())) {
                continue;
            }

            User user = userRepository.findById(entry.userId())
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + entry.userId()));

            toSave.add(StudyMember.builder()
                .study(study)
                .user(user)
                .role(entry.role())
                .addedAt(Instant.now())
                .addedBy(addedBy)
                .build());
        }

        List<StudyMember> saved = studyMemberRepository.saveAll(toSave);
        return saved.stream().map(this::toResponse).toList();
    }

    private StudyMemberResponse toResponse(StudyMember m) {
        return new StudyMemberResponse(
            m.getId(),
            m.getUser().getId(),
            m.getUser().getUsername(),
            m.getRole(),
            m.getAddedAt()
        );
    }

    public List<StudyMemberResponse> getMembers(Long studyId) {
        return studyMemberRepository.findByStudyId(studyId)
            .stream().map(this::toResponse).toList();
    }

    public List<UserSummaryResponse> searchUsers(String username) {
        List<User> users = (username == null || username.isBlank())
            ? userRepository.findAll()
            : userRepository.findByUsernameContainingIgnoreCase(username);

        return users.stream()
            .map(u -> new UserSummaryResponse(
                u.getId(),
                u.getUsername(),
                toRoleNames(u.getRoles())
            ))
            .toList();
    }

    private List<String> toRoleNames(Set<UserRole> roles) {
        if (roles == null || roles.isEmpty()) {
            return List.of();
        }

        return roles.stream()
            .map(Enum::name)
            .sorted()
            .toList();
    }

}
