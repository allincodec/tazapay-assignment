package io.allincode.tazapay.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
public class ThreadPool {

    @Bean("tazapay-thread-pool")
    public ExecutorService tazaPayThreadPool() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

}
