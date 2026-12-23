package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.application.AssessmentDtos.*;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.UUID;

@Component
public class AssessmentJson {
    private final JsonMapper mapper = JsonMapper.builder().build();
    public String write(Object value) { return mapper.writeValueAsString(value); }
    public List<Option> options(String value) {
        return mapper.readValue(value, new TypeReference<List<Option>>() {});
    }
    public List<UUID> correctAnswers(String value) {
        return mapper.readValue(value, new TypeReference<List<UUID>>() {});
    }
    public List<GradedAnswer> gradedAnswers(String value) {
        return mapper.readValue(value, new TypeReference<List<GradedAnswer>>() {});
    }
}
