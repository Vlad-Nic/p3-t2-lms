package com.syskan.lms.enrollment.infrastructure;

import com.syskan.lms.enrollment.application.ContentCompletionProcessor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ContentCompletionListener {
    private final ContentCompletionDecoder decoder;
    private final ContentCompletionProcessor processor;

    public ContentCompletionListener(ContentCompletionDecoder decoder, ContentCompletionProcessor processor) {
        this.decoder = decoder;
        this.processor = processor;
    }

    @KafkaListener(id = "enrollment-content-completion", topics = ContentCompletionDecoder.TOPIC,
            groupId = "${spring.kafka.consumer.group-id}",
            autoStartup = "${lms.messaging.content-completion-enabled}")
    public void onCompletion(ConsumerRecord<String, String> record) {
        processor.process(decoder.decode(record));
    }
}
