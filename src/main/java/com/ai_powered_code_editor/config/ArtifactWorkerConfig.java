package com.ai_powered_code_editor.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
@EnableScheduling
public class ArtifactWorkerConfig {
    @Bean("artifactWorkerScheduler")
    public ThreadPoolTaskScheduler artifactWorkerScheduler() {
        var scheduler=new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2); // one consumer + heartbeat
        scheduler.setThreadNamePrefix("artifact-worker-");
        scheduler.setRemoveOnCancelPolicy(true);
        scheduler.setWaitForTasksToCompleteOnShutdown(false);
        return scheduler;
    }
}
