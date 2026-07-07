package com.example.weborder.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** Small dedicated pool for agent runs (1-CPU VM: keep it tiny). */
@Configuration
public class AgentExecutorConfig {

    @Bean(name = "agentRunExecutor")
    public ThreadPoolTaskExecutor agentRunExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(16);
        executor.setThreadNamePrefix("agent-run-");
        executor.initialize();
        return executor;
    }
}
