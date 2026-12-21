package com.syskan.lms.course.infrastructure;

import java.util.Set;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

// ADR 0001: load db/seed/data-{dev,test,stage}.sql ONLY when app.seed.enabled=true.
// Runs after Flyway migrations; every script uses fixed UUIDs and INSERT IGNORE so reruns are safe.
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class SeedDataRunner implements ApplicationRunner {
    private static final Set<String> ALLOWED_ENVIRONMENTS = Set.of("dev", "test", "stage");

    private final DataSource dataSource;
    private final String environment;

    public SeedDataRunner(DataSource dataSource, @Value("${app.seed.environment:dev}") String environment) {
        this.dataSource = dataSource;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed(environment);
    }

    void seed(String env) {
        if (!ALLOWED_ENVIRONMENTS.contains(env)) {
            throw new IllegalArgumentException("Unsupported seed environment: " + env);
        }
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                new ClassPathResource("db/seed/data-" + env + ".sql"));
        populator.execute(dataSource);
    }
}
