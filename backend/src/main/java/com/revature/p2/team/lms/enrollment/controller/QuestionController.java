
package com.revature.p2.team.lms.enrollment.controller;

import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.enrollment.dto.*;
import com.revature.p2.team.lms.enrollment.service.QuestionManagementService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Trainer endpoints for managing questions and answer options.
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('TRAINER')")
public class QuestionController {

    private final QuestionManagementService managementService;
    private final CurrentUser currentUser;

    public QuestionController(
            QuestionManagementService managementService,
            CurrentUser currentUser) {

        this.managementService = managementService;
        this.currentUser = currentUser;
    }

    @PostMapping("/assessments/{assessmentId}/questions")
    public ResponseEntity<QuestionResponse> addQuestion(
            @PathVariable Long assessmentId,
            @Valid @RequestBody QuestionRequest request) {

        QuestionResponse response = managementService.addQuestion(
                currentUser.id(),
                assessmentId,
                request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/assessments/{assessmentId}/questions")
    public ResponseEntity<List<QuestionResponse>> getQuestions(
            @PathVariable Long assessmentId) {

        List<QuestionResponse> response = managementService.getQuestions(
                currentUser.id(),
                assessmentId);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/questions/{questionId}")
    public ResponseEntity<QuestionResponse> updateQuestion(
            @PathVariable Long questionId,
            @Valid @RequestBody QuestionRequest request) {

        QuestionResponse response = managementService.updateQuestion(
                currentUser.id(),
                questionId,
                request);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/questions/{questionId}")
    public ResponseEntity<Void> deleteQuestion(
            @PathVariable Long questionId) {

        managementService.deleteQuestion(
                currentUser.id(),
                questionId);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/questions/{questionId}/options")
    public ResponseEntity<QuestionOptionResponse> addOption(
            @PathVariable Long questionId,
            @Valid @RequestBody QuestionOptionRequest request) {

        QuestionOptionResponse response = managementService.addOption(
                currentUser.id(),
                questionId,
                request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/questions/{questionId}/options")
    public ResponseEntity<List<QuestionOptionResponse>> getOptions(
            @PathVariable Long questionId) {

        List<QuestionOptionResponse> response = managementService.getOptions(
                currentUser.id(),
                questionId);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/options/{optionId}")
    public ResponseEntity<QuestionOptionResponse> updateOption(
            @PathVariable Long optionId,
            @Valid @RequestBody QuestionOptionRequest request) {

        QuestionOptionResponse response = managementService.updateOption(
                currentUser.id(),
                optionId,
                request);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/options/{optionId}")
    public ResponseEntity<Void> deleteOption(
            @PathVariable Long optionId) {

        managementService.deleteOption(
                currentUser.id(),
                optionId);

        return ResponseEntity.noContent().build();
    }
}
