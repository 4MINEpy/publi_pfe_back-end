package com.tunisys.pfe2026.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.tunisys.pfe2026.entity.StudyVersion;

@Repository
public interface StudyVersionRepository extends JpaRepository<StudyVersion, Long> {
    
    List<StudyVersion> findByStudyIdOrderByMajorVersionDescMinorVersionDesc(Long studyId);
    
    @Query("SELECT sv FROM StudyVersion sv WHERE sv.study.id = :studyId AND sv.isDraft = false " +
           "ORDER BY sv.majorVersion DESC, sv.minorVersion DESC LIMIT 1")
    Optional<StudyVersion> findLatestFrozenByStudyId(@Param("studyId") Long studyId);
    
    @Query("SELECT sv FROM StudyVersion sv WHERE sv.study.id = :studyId AND sv.isDraft = true")
    Optional<StudyVersion> findDraftByStudyId(@Param("studyId") Long studyId);
    
    List<StudyVersion> findByStudyIdAndIsDraftFalseOrderByMajorVersionDescMinorVersionDesc(Long studyId);
    
    boolean existsByStudyId(Long studyId);
}
