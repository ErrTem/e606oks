package org.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.RollbackOn;

@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)
@SpringBootApplication(scanBasePackages = {"org.example", "database", "config"})
public class SoundboardApplication {
    public static void main(String[] args) {
        SpringApplication.run(SoundboardApplication.class, args);
    }
}
