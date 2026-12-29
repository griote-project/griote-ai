package com.grioteproject.ai.infrastructure.runtime;

import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class RuntimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** One virtual thread per streamed answer: blocking on the model costs no platform thread. */
    @Bean(destroyMethod = "close")
    ExecutorService answerExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
