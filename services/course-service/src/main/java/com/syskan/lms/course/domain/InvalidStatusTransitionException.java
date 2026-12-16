package com.syskan.lms.course.domain;

// Thrown when CourseStatus.canMoveTo() says no, e.g. archiving a DRAFT. The API will answer 409.
public class InvalidStatusTransitionException extends CourseException {

    public InvalidStatusTransitionException(CourseStatus from, CourseStatus to) {
        super("INVALID_STATUS", "A " + from + " course cannot move to " + to);
    }
}
