package com.example.weborder.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables the audit agent's periodic sweep (see AgentAuditServiceImpl). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
