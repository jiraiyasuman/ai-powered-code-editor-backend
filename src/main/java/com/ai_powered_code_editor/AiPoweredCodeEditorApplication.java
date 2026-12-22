package com.ai_powered_code_editor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class AiPoweredCodeEditorApplication {

	public static void main(String[] args) {
		SpringApplication.run(AiPoweredCodeEditorApplication.class, args);
	}

}
