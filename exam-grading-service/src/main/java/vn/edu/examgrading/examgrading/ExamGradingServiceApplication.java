package vn.edu.examgrading.examgrading;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;
import vn.edu.examgrading.common.api.GlobalExceptionHandler;
import vn.edu.examgrading.common.api.ServiceRequestLoggingFilter;

@SpringBootApplication
@EnableScheduling
@Import({GlobalExceptionHandler.class, ServiceRequestLoggingFilter.class})
public class ExamGradingServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ExamGradingServiceApplication.class, args);
    }
}
