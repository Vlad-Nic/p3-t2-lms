package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import com.syskan.lms.enrollment.common.ApiException;
import com.syskan.lms.enrollment.domain.*;
import com.syskan.lms.enrollment.infrastructure.*;
import com.syskan.lms.enrollment.support.MySqlTestBase;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "lms.ai.enabled=true")
@AutoConfigureMockMvc
@Transactional
class AiDraftIntegrationTest extends MySqlTestBase {
    private final UUID course=UUID.randomUUID(), lesson=UUID.randomUUID(), trainer=UUID.randomUUID();
    @Autowired AssessmentService assessments;
    @Autowired QuestionService questions;
    @Autowired AiDraftService service;
    @Autowired AiDraftParser parser;
    @Autowired AiDependencyGuard guard;
    @Autowired MockMvc mvc;
    @MockitoBean LessonContentClient content;
    @MockitoBean SpringAiQuestionGenerator generator;
    @MockitoBean CourseClient courses;
    @MockitoBean JwtDecoder decoder;

    @BeforeEach void setup() {
        when(content.get(lesson,"trainer")).thenReturn(new LessonContentClient.LessonContent(lesson,course,"Java bytecode"));
        when(generator.generate("Java bytecode",1)).thenReturn(AiDraftParserTest.GOOD);
        when(courses.get(eq(course),anyString())).thenReturn(new CourseClient.CourseReference(course,trainer));
        for (String role : List.of("trainer","other","learner","admin")) {
            String jwtRole=role.equals("other")?"TRAINER":role.toUpperCase(Locale.ROOT);
            when(decoder.decode(role)).thenReturn(Jwt.withTokenValue(role).header("alg","RS256")
                    .subject((role.equals("trainer")?trainer:UUID.randomUUID()).toString())
                    .claim("roles",List.of(jwtRole)).claim("status","ACTIVE").build());
        }
    }

    @Test void draftRequiresReviewAndEditsRequireReapproval() throws Exception {
        UUID a = draft();
        UUID manual = questions.add(a,trainer,new QuestionRequest(1,"Manual?",QuestionType.SINGLE_CHOICE,1,
                List.of(new Option(UUID.randomUUID(),"yes"),new Option(UUID.randomUUID(),"no")),List.of())).id();
        // Complete the manual question so publication failure can only be due to unapproved AI draft.
        var m = questions.list(a).getFirst();
        questions.update(manual,new QuestionRequest(1,m.prompt(),m.type(),1,m.options(),List.of(m.options().getFirst().id())));
        String request = "{\"lessonId\":\""+lesson+"\",\"count\":1}";
        mvc.perform(post("/api/v1/assessments/{id}/questions/ai-draft",a).header("Authorization","Bearer trainer")
                .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].source").value("AI_DRAFT"))
                .andExpect(jsonPath("$[0].status").value("DRAFT")).andExpect(jsonPath("$[0].position").value(2));
        var generated = questions.list(a).getLast();
        assertThat(generated.correctAnswers()).containsExactly(generated.options().getFirst().id());
        mvc.perform(post("/api/v1/assessments/{id}/publish",a).header("Authorization","Bearer trainer"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/questions/{id}/approve",generated.id()).header("Authorization","Bearer other"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/questions/{id}/approve",manual).header("Authorization","Bearer trainer"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/questions/{id}/approve",generated.id()).header("Authorization","Bearer trainer"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        var edited = questions.update(generated.id(),new QuestionRequest(2,"Edited?",generated.type(),1,
                generated.options(),generated.correctAnswers()));
        assertThat(edited.status()).isEqualTo(QuestionStatus.DRAFT);
        questions.approveAiDraft(generated.id());
        assertThat(assessments.publish(a).status()).isEqualTo(AssessmentStatus.PUBLISHED);
    }

    @Test void incorrectCourseBlankTextInvalidOutputAndDisabledDoNotSave() {
        UUID a = draft();
        when(content.get(lesson,"trainer")).thenReturn(new LessonContentClient.LessonContent(lesson,UUID.randomUUID(),"text"));
        assertThatThrownBy(() -> service.draft(a,trainer,lesson,1,"trainer")).isInstanceOf(ApiException.class);
        for (String invalid : new String[]{null," ","x".repeat(8001)}) {
            when(content.get(lesson,"trainer")).thenReturn(new LessonContentClient.LessonContent(lesson,course,invalid));
            assertThatThrownBy(() -> service.draft(a,trainer,lesson,1,"trainer")).isInstanceOf(AssessmentProblem.class);
        }
        assertThatThrownBy(() -> service.draft(a,trainer,null,1,"trainer")).isInstanceOf(AssessmentProblem.class);
        assertThatThrownBy(() -> service.draft(a,trainer,lesson,0,"trainer")).isInstanceOf(AssessmentProblem.class);
        assertThatThrownBy(() -> service.draft(a,trainer,lesson,6,"trainer")).isInstanceOf(AssessmentProblem.class);
        when(content.get(lesson,"trainer")).thenReturn(new LessonContentClient.LessonContent(lesson,course,"Java bytecode"));
        when(generator.generate("Java bytecode",1)).thenReturn("not json");
        assertThatThrownBy(() -> service.draft(a,trainer,lesson,1,"trainer")).isInstanceOf(ApiException.class);
        var disabled = new AiDraftService(assessments,questions,content,generator,parser,guard,false);
        assertThatThrownBy(() -> disabled.draft(a,trainer,lesson,1,"trainer")).isInstanceOf(ApiException.class);
        assertThat(questions.list(a)).isEmpty();
    }

    @Test void unauthorizedAndInvalidHttpRequests() throws Exception {
        UUID a = draft();
        String request = "{\"lessonId\":\""+lesson+"\",\"count\":1}";
        for (String token : List.of("other","learner","admin")) {
            mvc.perform(post("/api/v1/assessments/{id}/questions/ai-draft",a).header("Authorization","Bearer "+token)
                    .contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isForbidden());
        }
        mvc.perform(post("/api/v1/assessments/{id}/questions/ai-draft",a)
                .contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/assessments/{id}/questions/ai-draft",a).header("Authorization","Bearer trainer")
                .contentType(MediaType.APPLICATION_JSON).content("{\"count\":6}")).andExpect(status().isBadRequest());
        verifyNoInteractions(content,generator);
    }

    @Test void dependencyFailuresKeepDraftsEmptyAndAccessErrorsIntact() {
        UUID a = draft();
        for (var status : List.of(org.springframework.http.HttpStatus.NOT_FOUND,
                org.springframework.http.HttpStatus.FORBIDDEN,
                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)) {
            doThrow(new ApiException(status,"TEST","failure")).when(content).get(lesson,"trainer");
            assertThatThrownBy(() -> service.draft(a,trainer,lesson,1,"trainer"))
                    .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(status));
        }
        verifyNoInteractions(generator);
        assertThat(questions.list(a)).isEmpty();
    }

    @Test void breakerOpensAfterTwentyFailuresAndSkipsDependency() {
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        for (int i = 0; i < 20; i++) {
            assertThatThrownBy(() -> guard.call("test-ai-breaker", () -> {
                calls.incrementAndGet();
                throw new IllegalStateException("down");
            })).isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode()).isEqualTo("AI_UNAVAILABLE"));
        }
        assertThatThrownBy(() -> guard.call("test-ai-breaker", calls::incrementAndGet))
                .isInstanceOf(ApiException.class);
        assertThat(calls.get()).isEqualTo(20);
    }

    @Test void hungDependencyReturnsUnavailable() {
        var release = new java.util.concurrent.CountDownLatch(1);
        try {
            assertThatThrownBy(() -> guard.call("test-ai-timeout", () -> {
                try {
                    release.await(8, java.util.concurrent.TimeUnit.SECONDS);
                    return "too late";
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("cancelled", ex);
                }
            })).isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode()).isEqualTo("AI_UNAVAILABLE"));
        } finally {
            release.countDown();
        }
    }

    private UUID draft() { return assessments.create(course,trainer,new AssessmentRequest("Quiz",null,70)).id(); }
}
