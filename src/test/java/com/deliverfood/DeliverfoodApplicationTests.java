package com.deliverfood;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// the dev profile creates the schema and runs DevRunner as a smoke test of the repositories
@SpringBootTest
@ActiveProfiles("dev")
class DeliverfoodApplicationTests {

    @Test
    void contextLoads() {
    }

}
