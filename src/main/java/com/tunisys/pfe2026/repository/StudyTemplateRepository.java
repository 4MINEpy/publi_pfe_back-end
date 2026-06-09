package com.tunisys.pfe2026.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tunisys.pfe2026.entity.StudyTemplate;

public interface StudyTemplateRepository extends JpaRepository<StudyTemplate, Long> {

    List<StudyTemplate> findByStudyIdOrderByOrderNumberAsc(Long studyId);

    List<StudyTemplate> findByTemplateId(Long templateId);
}
