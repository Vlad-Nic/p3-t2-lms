package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;

@Component
public class AiDraftParser {
    public record Generated(String prompt, List<String> options, int correctIndex) {}
    private final JsonMapper json = JsonMapper.builder().enable(
            DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
            DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    public List<Generated> parse(String output, int count) {
        if (output == null || output.length() > 24000) throw unavailable();
        JsonNode array;
        try {
            array = json.readTree(output);
        } catch (JacksonException ex) {
            throw unavailable();
        }
        if (array == null || !array.isArray() || array.size() != count) throw unavailable();
        List<Generated> result = new ArrayList<>();
        Set<String> prompts = new HashSet<>();
        for (JsonNode item : array) {
            if (!item.isObject() || item.size() != 3) throw unavailable();
            String prompt = text(item.path("prompt"), 500);
            if (!prompts.add(prompt.toLowerCase(Locale.ROOT))) throw unavailable();
            JsonNode choices = item.path("options");
            if (!choices.isArray() || choices.size() != 4) throw unavailable();
            List<String> options = new ArrayList<>();
            Set<String> unique = new HashSet<>();
            for (JsonNode choice : choices) {
                String option = text(choice, 250);
                if (!unique.add(option.toLowerCase(Locale.ROOT))) throw unavailable();
                options.add(option);
            }
            JsonNode index = item.path("correctIndex");
            if (!index.isIntegralNumber() || !Set.of("0", "1", "2", "3").contains(index.asText())) {
                throw unavailable();
            }
            result.add(new Generated(prompt, List.copyOf(options), index.asInt()));
        }
        return List.copyOf(result);
    }

    private String text(JsonNode node, int max) {
        if (!node.isTextual()) throw unavailable();
        String value = node.asText().trim();
        if (value.isBlank() || value.length() > max) throw unavailable();
        return value;
    }

    static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                "AI drafting is unavailable; create questions manually or retry later");
    }
}
