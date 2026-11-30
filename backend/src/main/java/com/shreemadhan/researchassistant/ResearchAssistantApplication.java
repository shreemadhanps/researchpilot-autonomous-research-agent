package com.shreemadhan.researchassistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point of the backend.
 * Run it with:  mvn spring-boot:run
 * @EnableScheduling switches on the autonomous scheduled workflows.
 */
@SpringBootApplication
@EnableScheduling
public class ResearchAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResearchAssistantApplication.class, args);
    }
}
