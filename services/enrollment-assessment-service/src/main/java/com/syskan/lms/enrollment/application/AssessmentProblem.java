package com.syskan.lms.enrollment.application;

/** Typed business error; REST status mapping will be installed in the next PR. */
public class AssessmentProblem extends RuntimeException {
    public enum Code { NOT_FOUND, INVALID_INPUT, INVALID_STATE, INVALID_CONFIGURATION, ENROLLMENT_REQUIRED }
    private final Code code;

    public AssessmentProblem(Code code, String message) {
        super(message);
        this.code = code;
    }

    public Code getCode() { return code; }
}
