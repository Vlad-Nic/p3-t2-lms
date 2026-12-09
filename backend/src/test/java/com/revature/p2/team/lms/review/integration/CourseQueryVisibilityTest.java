package com.revature.p2.team.lms.review.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.course.dto.CourseResponse;
import com.revature.p2.team.lms.course.service.CourseQueryService;

@ExtendWith(MockitoExtension.class)
class CourseQueryVisibilityTest {

    private static final Long COURSE_ID = 7L;

    @Mock
    private CourseQueryService courseQueryService;

    @InjectMocks
    private CourseQueryVisibility courseVisibility;

    @Test
    void visibleCoursePassesTheCheck() {
        when(courseQueryService.getCourseDetails(COURSE_ID)).thenReturn(mock(CourseResponse.class));

        courseVisibility.requireVisible(COURSE_ID);

        verify(courseQueryService).getCourseDetails(COURSE_ID);
    }

    @Test
    void hiddenCourseFailsTheCheck() {
        when(courseQueryService.getCourseDetails(COURSE_ID)).thenThrow(new NotFoundException("Course 7 was not found"));

        assertThatThrownBy(() -> courseVisibility.requireVisible(COURSE_ID))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void findTitleReturnsTheCourseTitle() {
        CourseResponse course = mock(CourseResponse.class);
        when(course.title()).thenReturn("Java Basics");
        when(courseQueryService.getCourseDetails(COURSE_ID)).thenReturn(course);

        assertThat(courseVisibility.findTitle(COURSE_ID)).contains("Java Basics");
    }

    @Test
    void findTitleIsEmptyForAMissingCourse() {
        when(courseQueryService.getCourseDetails(COURSE_ID)).thenThrow(new NotFoundException("Course 7 was not found"));

        assertThat(courseVisibility.findTitle(COURSE_ID)).isEmpty();
    }
}
