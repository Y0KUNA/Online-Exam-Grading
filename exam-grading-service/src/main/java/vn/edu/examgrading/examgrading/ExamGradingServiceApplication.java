package vn.edu.examgrading.examgrading;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ExamGradingServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ExamGradingServiceApplication.class, args);
    }
}
