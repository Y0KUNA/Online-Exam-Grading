package vn.edu.examgrading.resultreview;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Import;
import vn.edu.examgrading.common.api.GlobalExceptionHandler;
import vn.edu.examgrading.common.api.ServiceRequestLoggingFilter;
@SpringBootApplication @EnableScheduling @Import({GlobalExceptionHandler.class, ServiceRequestLoggingFilter.class}) public class ResultReviewServiceApplication { public static void main(String[] args) { SpringApplication.run(ResultReviewServiceApplication.class, args); } }
