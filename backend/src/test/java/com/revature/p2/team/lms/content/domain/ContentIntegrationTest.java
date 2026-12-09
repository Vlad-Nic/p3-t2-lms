package com.revature.p2.team.lms.content.domain;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.revature.p2.team.lms.content.dto.ProgressRequest;
import com.revature.p2.team.lms.content.repository.CourseModuleRepository;
import com.revature.p2.team.lms.content.repository.LearnerProgressRepository;
import com.revature.p2.team.lms.content.repository.LearningResourceRepository;
import com.revature.p2.team.lms.content.repository.LessonRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ContentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseModuleRepository courseModuleRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private LearningResourceRepository learningResourceRepository;

    @Autowired
    private LearnerProgressRepository learnerProgressRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        learnerProgressRepository.deleteAll();
        learningResourceRepository.deleteAll();
        lessonRepository.deleteAll();
        courseModuleRepository.deleteAll();
    }

    @Test
    @WithMockUser(username = "trainer1@lms.dev", roles = {"TRAINER"})
    void retrieveCourseContentWithNestedLessonsAndResources() throws Exception {

        Long courseId = 1L;

        CourseModule firstModule = courseModuleRepository.save(
            new CourseModule(courseId, "Module A", "First module", 1, 10L)
        );

        CourseModule secondModule = courseModuleRepository.save(
            new CourseModule(courseId, "Module B", "Second module", 2, 10L)
        );

        Lesson firstLesson = lessonRepository.save(
            new Lesson(firstModule, "Lesson 1", "First lesson", 1, true, 10L)
        );

        lessonRepository.save(
            new Lesson(firstModule, "Lesson 2", "Second lesson", 2, false, 10L)
        );

        learningResourceRepository.save(
            new LearningResource(
                firstLesson,
                "Video Resource",
                "Intro video",
                ResourceType.VIDEO,
                "https://example.com/video",
                null,
                "video/mp4",
                1,
                10L
            )
        );

        learningResourceRepository.save(
            new LearningResource(
                firstLesson,
                "Document Resource",
                "Supporting PDF",
                ResourceType.DOCUMENT,
                "https://example.com/doc",
                "guide.pdf",
                "application/pdf",
                2,
                10L
            )
        );

        mockMvc.perform(
                get("/api/v1/courses/{courseId}/content", courseId)
                    .contentType(MediaType.APPLICATION_JSON)
            )
            .andDo(print())
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$[0].title").value("Module A"))
            .andExpect(jsonPath("$[0].position").value(1))
            .andExpect(jsonPath("$[1].title").value("Module B"))
            .andExpect(jsonPath("$[1].position").value(2))
            .andExpect(jsonPath("$[0].lessons[0].title").value("Lesson 1"))
            .andExpect(jsonPath("$[0].lessons[0].position").value(1))
            .andExpect(jsonPath("$[0].lessons[1].title").value("Lesson 2"))
            .andExpect(jsonPath("$[0].lessons[1].position").value(2))
            .andExpect(jsonPath("$[0].lessons[0].resources[0].title").value("Video Resource"))
            .andExpect(jsonPath("$[0].lessons[0].resources[0].displayOrder").value(1))
            .andExpect(jsonPath("$[0].lessons[0].resources[1].title").value("Document Resource"))
            .andExpect(jsonPath("$[0].lessons[0].resources[1].displayOrder").value(2));
    }

    @Test
    @WithMockUser(username = "learner1@lms.dev", roles = {"LEARNER"})
    void learnerProgressWorkflowMarksCourseComplete() throws Exception {

        Long courseId = 1L;
        Long learnerId = 100L;

        CourseModule module = courseModuleRepository.save(
            new CourseModule(courseId, "Module A", "Core module", 1, 10L)
        );

        Lesson lesson = lessonRepository.save(
            new Lesson(module, "Required Lesson", "Must complete", 1, true, 10L)
        );

        ProgressRequest progressRequest = new ProgressRequest();
        progressRequest.setProgressPercent(50);

        mockMvc.perform(
                put("/api/v1/learners/{learnerId}/lessons/{lessonId}/progress",
                        learnerId, lesson.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(progressRequest))
            )
            .andDo(print())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.learnerId").value(learnerId))
            .andExpect(jsonPath("$.progressPercent").value(50))
            .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(
                post("/api/v1/learners/{learnerId}/lessons/{lessonId}/complete",
                        learnerId, lesson.getId())
                    .contentType(MediaType.APPLICATION_JSON)
            )
            .andDo(print())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.learnerId").value(learnerId))
            .andExpect(jsonPath("$.progressPercent").value(100))
            .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(
                get("/api/v1/learners/{learnerId}/courses/{courseId}/completion",
                        learnerId, courseId)
                    .contentType(MediaType.APPLICATION_JSON)
            )
            .andDo(print())
            .andExpect(status().isOk())
            .andExpect(content().string("true"));

        LearnerProgress savedProgress = learnerProgressRepository
            .findByLearnerIdAndLesson_Id(learnerId, lesson.getId())
            .orElseThrow();

        assertNotNull(savedProgress);
        assertEquals(100, savedProgress.getProgressPercent());
        assertEquals(ProgressStatus.COMPLETED, savedProgress.getStatus());
        assertNotNull(savedProgress.getCompletedAt());
    }
}