package com.syskan.lms.review;

import static org.assertj.core.api.Assertions.assertThatCode;

import com.syskan.lms.review.support.MySqlTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ReviewServiceApplicationTest extends MySqlTestBase {

    @Test
    void contextLoads() {
    }

    @Test
    void mainStartsTheApplication() {
        String[] args = {
                "--server.port=0",
                "--spring.datasource.url=" + MYSQL.getJdbcUrl(),
                "--spring.datasource.username=" + MYSQL.getUsername(),
                "--spring.datasource.password=" + MYSQL.getPassword(),
                "--lms.outbox.enabled=false",
                "--spring.kafka.template.observation-enabled=false",
                "--spring.kafka.listener.observation-enabled=false",
                "--management.tracing.export.enabled=false"
        };
        assertThatCode(() -> ReviewServiceApplication.main(args)).doesNotThrowAnyException();
    }
}
