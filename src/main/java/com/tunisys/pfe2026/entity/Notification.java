package com.tunisys.pfe2026.entity;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "notifications")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder

public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column
    private String message;
    @Column
    private boolean isRead;
    @Column
    private String type;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /**
     * The study this notification is anchored to, or {@code null} for notifications that have no
     * study context (e.g. template-related notifications).
     */
    @ManyToOne
    @JoinColumn(name = "study_id")
    private Study study;

    /**
     * The template this notification is anchored to, or {@code null} for notifications that have
     * no template context.
     */
    @ManyToOne
    @JoinColumn(name = "template_id")
    private Template template;
}