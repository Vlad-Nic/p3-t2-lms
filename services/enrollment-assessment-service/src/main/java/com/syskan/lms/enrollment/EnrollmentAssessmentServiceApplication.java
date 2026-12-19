package com.syskan.lms.enrollment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

// Entry point of enrollment-assessment-service, the P3 home of Module 4.
// It runs as its own app with its own database; it never reads another service's tables.
@SpringBootApplication
@EnableScheduling
public class EnrollmentAssessmentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnrollmentAssessmentServiceApplication.class, args);
    }
}
