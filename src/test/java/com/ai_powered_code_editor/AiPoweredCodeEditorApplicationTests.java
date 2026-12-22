package com.ai_powered_code_editor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

@EnabledIfEnvironmentVariable(named = "RUN_FULL_CONTEXT_TEST", matches = "true")
@SpringBootTest(properties = "app.password-reset.worker-enabled=false")
class AiPoweredCodeEditorApplicationTests {

	@Test
	void contextLoads() {
	}

}
