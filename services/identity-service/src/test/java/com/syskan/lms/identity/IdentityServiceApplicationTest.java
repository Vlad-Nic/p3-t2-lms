package com.syskan.lms.identity;

import com.syskan.lms.identity.support.MySqlTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Smoke test: the app starts, Flyway runs V1 and Hibernate validates every entity against it.
// main() is not called here (it would start a second app that never closes); it is excluded from JaCoCo.
@SpringBootTest
class IdentityServiceApplicationTest extends MySqlTestBase {

    @Test
    void contextLoads() {
        // Reaching this line means Spring, Flyway and schema validation all succeeded.
    }
}
