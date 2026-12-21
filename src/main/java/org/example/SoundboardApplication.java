package org.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {"org.example", "database", "config"})
public class SoundboardApplication {
    public static void main(String[] args) {
        SpringApplication.run(SoundboardApplication.class, args);
    }
}
