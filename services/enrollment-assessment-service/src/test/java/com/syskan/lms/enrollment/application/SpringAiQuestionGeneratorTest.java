package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.common.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.ObjectProvider;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SpringAiQuestionGeneratorTest {
    @Test
    @SuppressWarnings("unchecked")
    void deterministicModelAndUnavailableProvider() {
        ObjectProvider<ChatModel> models = mock(ObjectProvider.class);
        ChatModel model = mock(ChatModel.class, CALLS_REAL_METHODS);
        var generator = new SpringAiQuestionGenerator(models);
        assertThatThrownBy(() -> generator.generate("Java",1)).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("AI_UNAVAILABLE"));

        when(models.getIfAvailable()).thenReturn(model);
        // Fixed model response: no external requests, API keys or paid provider in tests.
        doReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(AiDraftParserTest.GOOD)))))
                .when(model).call(any(Prompt.class));
        assertThat(generator.generate("Java code: { int x = 1; }",1)).isEqualTo(AiDraftParserTest.GOOD);
        verify(model).call(any(Prompt.class));

        doThrow(new IllegalStateException("provider down")).when(model).call(any(Prompt.class));
        assertThatThrownBy(() -> generator.generate("Java",1)).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("AI_UNAVAILABLE"));
    }
}
