package com.gauri.vanguard_hr.config;

import com.gauri.vanguard_hr.tenant.TenantTaskDecorator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {

    /** Writes interview questions for single evaluations. Two workers keep the free tier happy. */
    @Bean(name = "aiTaskExecutor")
    public ThreadPoolTaskExecutor aiTaskExecutor() {
        return pool(2, 200, "ai-");
    }

    /** Takes one imported resume at a time from parsing to finished. Three resumes progress together. */
    @Bean(name = "importTaskExecutor")
    public ThreadPoolTaskExecutor importTaskExecutor() {
        return pool(3, 300, "import-");
    }

    private ThreadPoolTaskExecutor pool(int threads, int queue, String prefix) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(queue);
        executor.setThreadNamePrefix(prefix);
        executor.setTaskDecorator(new TenantTaskDecorator());
        return executor;
    }
}