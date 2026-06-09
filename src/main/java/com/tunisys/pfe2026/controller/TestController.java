package com.tunisys.pfe2026.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/test")
public class TestController {
    @GetMapping("/admin")
    @PreAuthorize("hasAuthority('ADMIN')")
    public String adminEndpoint() {
        return "Hello Admin!";
    }

    @GetMapping("/engineer")
    @PreAuthorize("hasAuthority('ENGINEER')")
    public String engineerEndpoint() {
        return "Hello Engineer!";
    }
}
