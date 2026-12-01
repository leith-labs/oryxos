package io.oryxos.boot;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class OryxosApplicationTests {

    @TempDir
    static Path home;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("oryxos.home", home::toString);
    }

    @Test
    void contextLoads() {
    }
}
