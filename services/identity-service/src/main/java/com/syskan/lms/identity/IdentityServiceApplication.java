package com.syskan.lms.identity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// Entry point of identity-service, the P3 home of Module 1 (users, roles, tokens).
// It runs as its own app with its own database (identity_db); no other service reads its tables.
@SpringBootApplication
public class IdentityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IdentityServiceApplication.class, args);
    }
}
