package com.tunisys.pfe2026.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.tunisys.pfe2026.entity.SectionEdit;

@Repository
public interface SectionEditRepository extends JpaRepository<SectionEdit, Long> {
    
    List<SectionEdit> findByVersionIdOrderByEditedAtDesc(Long versionId);
    
    List<SectionEdit> findBySectionIdAndVersionIdOrderByEditedAtDesc(Long sectionId, Long versionId);
    
    @Query("SELECT se FROM SectionEdit se WHERE se.version.study.id = :studyId AND se.version.isDraft = true ORDER BY se.editedAt DESC")
    List<SectionEdit> findAllDraftEditsByStudyId(@Param("studyId") Long studyId);
    
    @Query("SELECT se FROM SectionEdit se WHERE se.section.id = :sectionId AND se.version.isDraft = true ORDER BY se.editedAt DESC")
    List<SectionEdit> findDraftEditsBySectionId(@Param("sectionId") Long sectionId);
}
