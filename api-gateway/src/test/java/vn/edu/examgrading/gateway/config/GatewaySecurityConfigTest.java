package vn.edu.examgrading.gateway.config;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import reactor.core.publisher.Mono;

/**
 * Role-matrix test for {@link GatewaySecurityConfig} (TICKET 06): the public
 * anonymous exam-level submission lists and status streams are available to
 * their designated roles, while detailed submission data remains EXAM_OFFICE-only.
 */
@WebFluxTest(GatewaySecurityConfig.class)
@Import(GatewaySecurityConfig.class)
@SuppressWarnings("null")
class GatewaySecurityConfigTest {

    @Autowired
    private WebTestClient webClient;

    @MockitoBean
    private ReactiveJwtDecoder jwtDecoder;

    private void stubJwt(String role) {
        Jwt jwt = Jwt.withTokenValue("t")
            .header("alg", "RS256")
            .claim("role", role)
            .claim("sub", "user-1")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300))
            .build();
        when(jwtDecoder.decode(anyString())).thenReturn(Mono.just(jwt));
    }

    private WebTestClient.RequestHeadersSpec<?> get(String uri, String role) {
        stubJwt(role);
        return webClient.get().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer token");
    }

    private WebTestClient.RequestHeadersSpec<?> post(String uri, String role) {
        stubJwt(role);
        return webClient.post().uri(uri)
            .header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .header(HttpHeaders.CONTENT_TYPE, "application/json")
            .bodyValue("{}");
    }

    private WebTestClient.RequestHeadersSpec<?> put(String uri, String role) {
        stubJwt(role);
        return webClient.put().uri(uri)
            .header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .header(HttpHeaders.CONTENT_TYPE, "application/json")
            .bodyValue("{}");
    }

    @Test
    void submissionDetail_graderForbidden_officeAllowed() {
        String uri = "/api/v1/submissions/" + java.util.UUID.randomUUID();
        get(uri, "GRADER").exchange().expectStatus().isForbidden();
        get(uri, "EXAM_OFFICE").exchange().expectStatus().isNotFound(); // authorized, no route in slice
    }

    @Test
    void submissionIdentity_officeOnly() {
        String uri = "/api/v1/submissions/" + java.util.UUID.randomUUID() + "/identity";
        get(uri, "GRADER").exchange().expectStatus().isForbidden();
        get(uri, "COUNCIL").exchange().expectStatus().isForbidden();
        get(uri, "EXAM_OFFICE").exchange().expectStatus().isNotFound();
    }

    @Test
    void submissionFiles_andPseudonymPut_officeOnly() {
        String base = "/api/v1/submissions/" + java.util.UUID.randomUUID();
        get(base + "/files", "GRADER").exchange().expectStatus().isForbidden();
        get(base + "/files", "EXAM_OFFICE").exchange().expectStatus().isNotFound();
        stubJwt("GRADER");
        webClient.put().uri(base + "/pseudonym")
            .header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .exchange().expectStatus().isForbidden();
        stubJwt("EXAM_OFFICE");
        webClient.put().uri(base + "/pseudonym")
            .header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .exchange().expectStatus().isNotFound();
    }

    @Test
    void councilCanReadAnonymousExamSubmissionList_andAuthorizedRolesCanReadEvents() {
        String base = "/api/v1/exams/" + java.util.UUID.randomUUID() + "/submissions";
        get(base, "GRADER").exchange().expectStatus().isForbidden();
        get(base, "COUNCIL").exchange().expectStatus().isNotFound();
        get(base, "EXAM_OFFICE").exchange().expectStatus().isNotFound();
        get(base + "/events", "GRADER").exchange().expectStatus().isNotFound();
        get(base + "/events", "COUNCIL").exchange().expectStatus().isNotFound();
        get(base + "/events", "EXAM_OFFICE").exchange().expectStatus().isNotFound();
    }

    @Test
    void assignmentIsCouncilOnly() {
        String uri = "/api/v1/exams/" + java.util.UUID.randomUUID() + "/assignments";
        stubJwt("COUNCIL");
        webClient.post().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .exchange().expectStatus().isNotFound();
        stubJwt("EXAM_OFFICE");
        webClient.post().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .exchange().expectStatus().isForbidden();
    }

    @Test
    void assignmentRosterIsCouncilOnly() {
        String uri = "/api/v1/exams/" + java.util.UUID.randomUUID() + "/assignments";
        get(uri, "COUNCIL").exchange().expectStatus().isNotFound();
        get(uri, "EXAM_OFFICE").exchange().expectStatus().isForbidden();
        get(uri, "GRADER").exchange().expectStatus().isForbidden();
    }

    @Test
    void reviewAssignmentIsCouncilOnly() {
        String uri = "/api/v1/submissions/" + java.util.UUID.randomUUID() + "/assignments";
        stubJwt("COUNCIL");
        webClient.post().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .exchange().expectStatus().isNotFound();
        stubJwt("EXAM_OFFICE");
        webClient.post().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .exchange().expectStatus().isForbidden();
    }

    @Test
    void gradingOverviewIsCouncilOnly() {
        String uri = "/api/v1/exams/" + java.util.UUID.randomUUID() + "/grading-overview";
        get(uri, "GRADER").exchange().expectStatus().isForbidden();
        get(uri, "EXAM_OFFICE").exchange().expectStatus().isForbidden();
        get(uri, "COUNCIL").exchange().expectStatus().isNotFound();
    }

    @Test
    void examReads_stillAllowGraderAndCouncil() {
        // Regression guard: only the submissions subtree was tightened.
        get("/api/v1/exams", "GRADER").exchange().expectStatus().isNotFound();
        get("/api/v1/exams", "COUNCIL").exchange().expectStatus().isNotFound();
    }

    @Test
    void examLifecycleMutations_officeOnly() {
        // G2: PATCH /exams/{id} + POST activate/close are EXAM_OFFICE only.
        String exam = "/api/v1/exams/" + java.util.UUID.randomUUID();
        stubJwt("GRADER");
        webClient.patch().uri(exam).header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .header(HttpHeaders.CONTENT_TYPE, "application/json").bodyValue("{}")
            .exchange().expectStatus().isForbidden();
        post(exam + "/activate", "GRADER").exchange().expectStatus().isForbidden();
        post(exam + "/close", "COUNCIL").exchange().expectStatus().isForbidden();
        stubJwt("EXAM_OFFICE");
        webClient.patch().uri(exam).header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .header(HttpHeaders.CONTENT_TYPE, "application/json").bodyValue("{}")
            .exchange().expectStatus().isNotFound();
        post(exam + "/activate", "EXAM_OFFICE").exchange().expectStatus().isNotFound();
        post(exam + "/close", "EXAM_OFFICE").exchange().expectStatus().isNotFound();
    }

    @Test
    void examGraderRegistry_officeOnly_allMethods() {
        // G3: GET/POST/DELETE /exams/{id}/graders is EXAM_OFFICE only.
        String exam = "/api/v1/exams/" + java.util.UUID.randomUUID();
        String graders = exam + "/graders";
        String member = graders + "/" + java.util.UUID.randomUUID();
        get(graders, "GRADER").exchange().expectStatus().isForbidden();
        get(graders, "COUNCIL").exchange().expectStatus().isForbidden();
        post(graders, "GRADER").exchange().expectStatus().isForbidden();
        webClient.delete().uri(member).header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .exchange().expectStatus().isForbidden();
        get(graders, "EXAM_OFFICE").exchange().expectStatus().isNotFound();
        post(graders, "EXAM_OFFICE").exchange().expectStatus().isNotFound();
        stubJwt("EXAM_OFFICE");
        webClient.delete().uri(member).header(HttpHeaders.AUTHORIZATION, "Bearer token")
            .exchange().expectStatus().isNotFound();
    }

    @Test
    void unauthenticated_isUnauthorized() {
        webClient.get().uri("/api/v1/submissions/" + java.util.UUID.randomUUID())
            .exchange().expectStatus().isUnauthorized();
    }

    // ---------- R05: remark/withdraw/finalize/reviews role matrix ----------

    @Test
    void graderFlagReview_graderAndOfficeAllowed() {
        String uri = "/api/v1/submissions/" + java.util.UUID.randomUUID() + "/reviews";
        post(uri, "GRADER").exchange().expectStatus().isNotFound();
        post(uri, "EXAM_OFFICE").exchange().expectStatus().isNotFound();
        post(uri, "COUNCIL").exchange().expectStatus().isForbidden();
    }

    @Test
    void withdraw_officeOnly() {
        String uri = "/api/v1/reviews/" + java.util.UUID.randomUUID() + "/withdraw";
        post(uri, "EXAM_OFFICE").exchange().expectStatus().isNotFound();
        post(uri, "GRADER").exchange().expectStatus().isForbidden();
        post(uri, "COUNCIL").exchange().expectStatus().isForbidden();
    }

    @Test
    void remarkAndFinalize_officeOnly() {
        String base = "/api/v1/submissions/" + java.util.UUID.randomUUID();
        post(base + "/remark", "EXAM_OFFICE").exchange().expectStatus().isNotFound();
        post(base + "/remark", "GRADER").exchange().expectStatus().isForbidden();
        post(base + "/finalize", "EXAM_OFFICE").exchange().expectStatus().isNotFound();
        post(base + "/finalize", "GRADER").exchange().expectStatus().isForbidden();
    }

    @Test
    void submissionAssignments_councilOnly() {
        String uri = "/api/v1/submissions/" + java.util.UUID.randomUUID() + "/assignments";
        post(uri, "COUNCIL").exchange().expectStatus().isNotFound();
        post(uri, "EXAM_OFFICE").exchange().expectStatus().isForbidden();
        post(uri, "GRADER").exchange().expectStatus().isForbidden();
    }

    @Test
    void gradingPut_scores_graderAllowed_officeForbidden() {
        // Regression: PUT /api/v1/grading/** trước đây bị rule EXAM_OFFICE nuốt → GRADER 403.
        String uri = "/api/v1/grading/attempts/" + java.util.UUID.randomUUID() + "/scores";
        put(uri, "GRADER").exchange().expectStatus().isNotFound();
        put(uri, "EXAM_OFFICE").exchange().expectStatus().isForbidden();
    }
}
