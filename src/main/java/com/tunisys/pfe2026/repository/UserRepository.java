package com.tunisys.pfe2026.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.tunisys.pfe2026.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {
    User findByUsername(String username);

    List<User> findByUsernameContainingIgnoreCase(String username);

}
