package com.spring.springrestwithai.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables {@code @Scheduled} jobs (e.g. expired refresh-token cleanup).
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
