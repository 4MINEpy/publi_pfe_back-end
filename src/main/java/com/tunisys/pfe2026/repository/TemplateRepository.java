package com.tunisys.pfe2026.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tunisys.pfe2026.entity.Template;
import com.tunisys.pfe2026.entity.User;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

@RepositoryRestResource(exported = false)  // disables the auto /templates endpoint
public interface TemplateRepository extends JpaRepository<Template, Long> {

    List<Template> findByUserAndIsArchivedFalse(User user);

    List<Template> findBySharedTrueAndIsArchivedFalse();

    List<Template> findByUser(User user);

    List<Template> findByIsArchivedFalse();

    Optional<Template> findById(Long id);
}
