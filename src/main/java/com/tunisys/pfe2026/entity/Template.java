package com.tunisys.pfe2026.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.fasterxml.jackson.annotation.JsonBackReference;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@Table(name = "templates")
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Template {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column
    private String name;
    @Column
    private String description;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    private Map<String, Object> structure;
    @Column(name = "shared", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private Boolean shared=false;

    @ManyToOne
    @JoinColumn(name = "user_id",nullable = true)
    @JsonBackReference
    private User user;

    @Column
    private Instant createdAt;
    @Column
    private Instant updatedAt;

    @Column
    @Builder.Default
    private boolean isArchived=false;

    @Column
    @Builder.Default
    private boolean isOfficial = false; // new field to mark official templates

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<StudyTemplate> studyTemplates = new ArrayList<>();

}
