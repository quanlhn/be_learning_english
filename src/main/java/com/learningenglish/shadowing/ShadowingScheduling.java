package com.learningenglish.shadowing;

import org.springframework.context.annotation.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/** Slow speech calls never occupy the match/Telegram scheduler thread. */
@Configuration(proxyBeanMethods=false)
public class ShadowingScheduling {
    @Bean(name="taskScheduler")
    ThreadPoolTaskScheduler defaultScheduler() { return scheduler("application-scheduler-"); }
    @Bean(name="shadowingScheduler")
    ThreadPoolTaskScheduler shadowingScheduler() { return scheduler("shadowing-worker-"); }
    private ThreadPoolTaskScheduler scheduler(String prefix) {
        var scheduler=new ThreadPoolTaskScheduler();scheduler.setPoolSize(1);scheduler.setThreadNamePrefix(prefix);
        scheduler.setRemoveOnCancelPolicy(true);return scheduler;
    }
}
