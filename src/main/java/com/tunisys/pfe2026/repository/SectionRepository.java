package com.tunisys.pfe2026.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.tunisys.pfe2026.entity.Section;

public interface SectionRepository extends JpaRepository<Section, Long> {

    List<Section> findByStudyIdOrderByOrderNumberAsc(Long studyId);

    List<Section> findByLockedByUsername(String username);

    List<Section> findByLockedByIsNotNullAndLockedAtBefore(Instant threshold);

    List<Section> findByStudyIdAndLockedByIsNotNull(Long studyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Section s where s.id = :sectionId")
    Optional<Section> findByIdForUpdate(@Param("sectionId") Long sectionId);
}
