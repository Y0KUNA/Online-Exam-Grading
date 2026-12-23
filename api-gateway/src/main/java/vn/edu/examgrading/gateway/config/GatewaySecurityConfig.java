package vn.edu.examgrading.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.lang.NonNull;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfig {
    @Bean
    SecurityWebFilterChain securityFilterChain(@NonNull ServerHttpSecurity http) {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return http.csrf(csrf -> csrf.disable())
            .headers(headers -> headers.frameOptions(frame -> frame.disable()))
            .authorizeExchange(exchanges -> exchanges
                .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .pathMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/register/grader").permitAll()
                .pathMatchers(HttpMethod.POST, "/storage/original", "/storage/anonymized", "/storage/rubrics").permitAll()
                .pathMatchers("/.well-known/jwks.json", "/storage/original", "/storage/original/**", "/storage/anonymized", "/storage/anonymized/**", "/storage/rubrics", "/storage/rubrics/**", "/actuator/health", "/actuator/info").permitAll()
                .pathMatchers(HttpMethod.GET, "/api/v1/reviews/**").hasAnyRole("EXAM_OFFICE", "COUNCIL")
                .pathMatchers(HttpMethod.GET, "/api/v1/grading/**").hasRole("GRADER")
                .pathMatchers(HttpMethod.POST, "/api/v1/grading/**").hasRole("GRADER")
                .pathMatchers(HttpMethod.GET, "/api/v1/exams/*/results/**").hasRole("EXAM_OFFICE")
                .pathMatchers("/api/v1/exams/*/candidates/**").hasRole("EXAM_OFFICE")
                // G3: grader registry is EXAM_OFFICE-only for every method.
                .pathMatchers("/api/v1/exams/*/graders", "/api/v1/exams/*/graders/**").hasRole("EXAM_OFFICE")
                // Status streams contain only anonymized aggregate data. A grader
                // uses them to stop grading promptly when a paper enters review.
                .pathMatchers(HttpMethod.GET, "/api/v1/exams/*/submissions").hasAnyRole("EXAM_OFFICE", "COUNCIL")
                .pathMatchers(HttpMethod.GET, "/api/v1/exams/*/submissions/events").hasAnyRole("EXAM_OFFICE", "COUNCIL", "GRADER")
                .pathMatchers(HttpMethod.GET, "/api/v1/exams/*/submissions/**").hasRole("EXAM_OFFICE")
                .pathMatchers(HttpMethod.GET, "/api/v1/exams/*/grading-overview").hasRole("COUNCIL")
                .pathMatchers(HttpMethod.GET, "/api/v1/exams/*/assignments").hasRole("COUNCIL")
                .pathMatchers(HttpMethod.GET, "/api/v1/exams/**").hasAnyRole("EXAM_OFFICE", "GRADER", "COUNCIL")
                .pathMatchers(HttpMethod.POST, "/api/v1/reviews/*/decision", "/api/v1/reviews/*/council-decision").hasRole("COUNCIL")
                // Council owns both initial and regrade assignment decisions.
                // These specific rules must precede the EXAM_OFFICE catch-all below.
                .pathMatchers(HttpMethod.POST, "/api/v1/exams/*/assignments",
                    "/api/v1/exams/*/assignments/bulk", "/api/v1/submissions/*/assignments").hasRole("COUNCIL")
                .pathMatchers(HttpMethod.POST, "/api/v1/reviews/*/withdraw").hasRole("EXAM_OFFICE")
                // R05: GRADER flag bài được phân công; REMARK vẫn bị cấm ở service layer.
                .pathMatchers(HttpMethod.POST, "/api/v1/submissions/*/reviews").hasAnyRole("GRADER", "EXAM_OFFICE")
                .pathMatchers(HttpMethod.GET, "/api/v1/submissions/**").hasRole("EXAM_OFFICE")
                .pathMatchers(HttpMethod.POST, "/api/v1/exams/**", "/api/v1/submissions/**").hasRole("EXAM_OFFICE")
                // PUT /grading/** chỉ có endpoint chấm điểm của GRADER — rule này phải
                // đứng trước rule EXAM_OFFICE gộp, nếu không GRADER bị 403.
                .pathMatchers(HttpMethod.PUT, "/api/v1/grading/**").hasRole("GRADER")
                .pathMatchers(HttpMethod.PUT, "/api/v1/exams/**", "/api/v1/submissions/**").hasRole("EXAM_OFFICE")
                .pathMatchers(HttpMethod.PATCH, "/api/v1/exams/**").hasRole("EXAM_OFFICE")
                .pathMatchers(HttpMethod.DELETE, "/api/v1/exams/**", "/api/v1/submissions/**").hasRole("EXAM_OFFICE")
                .anyExchange().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(new ReactiveJwtAuthenticationConverterAdapter(converter)))).build();
    }
}
