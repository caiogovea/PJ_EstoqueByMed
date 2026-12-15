package br.com.bymed.logistica;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Verifica o comportamento de `DemoApplicationTests` e protege os fluxos cobertos por esta suíte.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
class DemoApplicationTests {
    @Test
    void contextLoads() {}
}
