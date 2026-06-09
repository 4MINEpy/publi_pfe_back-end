package com.tunisys.pfe2026.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.repository.UserRepository;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserRepository userRepository;
    
    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
    @GetMapping("/{username}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public User getUserByUsername(@PathVariable String username) {
        return userRepository.findByUsername(username);
    }
    
}
