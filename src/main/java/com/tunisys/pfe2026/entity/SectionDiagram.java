package com.tunisys.pfe2026.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "section_diagrams")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SectionDiagram {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column
    private String diagramType;

    @Column(columnDefinition = "TEXT")
    private String diagramCode;

    @Column
    private String diagramImagePath;

    @Column
    @Builder.Default
    private boolean isGeneratedByAI = false;

    @Column
    private Integer orderNumber;

    @Column
    private Instant createdAt;

    @Column
    private Instant updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = false)
    private Section section;
}