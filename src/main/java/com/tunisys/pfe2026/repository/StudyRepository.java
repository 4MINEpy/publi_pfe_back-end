package com.tunisys.pfe2026.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.User;

public interface StudyRepository extends JpaRepository<Study, Long> {

    List<Study> findByUserAndIsArchivedFalse(User user);

    List<Study> findByUser(User user);

        @Query("""
                SELECT DISTINCT s
                FROM Study s
                JOIN s.members sm
                WHERE sm.user.id = :userId
                    AND s.isArchived = false
                """)
        List<Study> findMemberStudiesByUserIdAndIsArchivedFalse(@Param("userId") Long userId);

    @Query("""
            SELECT DISTINCT s
            FROM Study s
            JOIN s.members sm
            WHERE sm.user.id = :userId
                AND s.status = com.tunisys.pfe2026.entity.StudyStatus.IN_REVIEW
                AND s.isArchived = false
            ORDER BY s.updatedAt DESC, s.id DESC
            """)
    List<Study> findInReviewStudiesForManager(@Param("userId") Long userId);

    List<Study> findByIsArchivedFalse();

    List<Study> findAll();
}
