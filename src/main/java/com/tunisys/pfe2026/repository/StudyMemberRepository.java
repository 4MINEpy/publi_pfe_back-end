package com.tunisys.pfe2026.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tunisys.pfe2026.entity.StudyMember;
import com.tunisys.pfe2026.entity.StudyMemberRole;

public interface StudyMemberRepository extends JpaRepository<StudyMember, Long> {
    List<StudyMember> findByStudyId(Long studyId);

    boolean existsByStudyIdAndUserId(Long studyId, Long userId);

    boolean existsByStudyIdAndRole(Long studyId, StudyMemberRole role);

    Optional<StudyMember> findFirstByStudyIdAndUserId(Long studyId, Long userId);

}
