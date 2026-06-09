package com.tunisys.pfe2026.repository;

import com.tunisys.pfe2026.entity.SectionDiagram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SectionDiagramRepository extends JpaRepository<SectionDiagram, Long> {
    List<SectionDiagram> findBySectionIdOrderByOrderNumber(Long sectionId);
}