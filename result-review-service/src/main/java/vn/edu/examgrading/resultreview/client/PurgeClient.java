package vn.edu.examgrading.resultreview.client;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import vn.edu.examgrading.common.security.ServiceRequestSigner;
import vn.edu.examgrading.common.security.SignedServiceRequest;

/**
 * Calls the three §9.3 purge commands on behalf of the retention scheduler.
 * Every call carries the HMAC service signature ({@code result-review-service})
 * and {@code Idempotency-Key=resultId:retention:v1} so replays are safe.
 * A 404 is treated as DONE — the target may already have been purged.
 */
@Component
@SuppressWarnings("null")
public class PurgeClient {

    private static final Logger log = LoggerFactory.getLogger(PurgeClient.class);
    private static final String CALLER = "result-review-service";

    private final RestTemplate restTemplate;
    private final String secret;
    private final String submissionBaseUrl;
    private final String gradingBaseUrl;
    private final String identityBaseUrl;

    public PurgeClient(RestTemplate restTemplate,
            @Value("${app.internal.hmac-secret}") String secret,
            @Value("${app.services.submission-url:http://localhost:8082}") String submissionBaseUrl,
            @Value("${app.services.exam-grading-url:http://localhost:8083}") String gradingBaseUrl,
            @Value("${app.services.identity-url:http://localhost:8081}") String identityBaseUrl) {
        this.restTemplate = restTemplate;
        this.secret = secret;
        this.submissionBaseUrl = trim(submissionBaseUrl);
        this.gradingBaseUrl = trim(gradingBaseUrl);
        this.identityBaseUrl = trim(identityBaseUrl);
    }

    /** Submission detail purge — deletes all ExamFile versions/objects + rows. */
    public void purgeSubmission(UUID resultId, UUID submissionId) {
        delete(submissionBaseUrl + "/internal/v1/submissions/" + submissionId + "/detail",
            idempotencyKey(resultId), "submission");
    }

    /** Exam&Grading detail purge — deletes question_score/attempt/assignment. */
    public void purgeGrading(UUID resultId, UUID submissionId) {
        delete(gradingBaseUrl + "/internal/v1/grading/submissions/" + submissionId + "/detail",
            idempotencyKey(resultId), "exam-grading");
    }

    /**
     * T28: council DISMISS of a MASK_INSUFFICIENT review returns the
     * submission to READY_FOR_GRADING. Idempotent — the status endpoint
     * replays 200 when already at the destination.
     */
    public void resumeGrading(UUID submissionId) {
        changeStatus(submissionId, "READY_FOR_GRADING", "REVIEW_REQUIRED", 100, null);
    }

    /** Reassert the hold of an open review; a no-op in the normal state. */
    public void restoreReviewHold(UUID submissionId) {
        String url = submissionBaseUrl + "/internal/v1/submissions/" + submissionId + "/restore-review-hold";
        SignedServiceRequest signed = ServiceRequestSigner.sign(secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        restTemplate.postForEntity(URI.create(url), new HttpEntity<>(headers), String.class);
    }

    /**
     * Signed {@code POST /internal/v1/submissions/{id}/status}. The endpoint is
     * idempotent (replay at destination → 200) and honors expectedStatus.
     */
    public void changeStatus(UUID submissionId, String newStatus, String expectedStatus,
            int progress, String reasonCode) {
        String url = submissionBaseUrl + "/internal/v1/submissions/" + submissionId + "/status";
        SignedServiceRequest signed = ServiceRequestSigner.sign(
            secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("newStatus", newStatus);
        payload.put("progress", progress);
        if (expectedStatus != null) payload.put("expectedStatus", expectedStatus);
        if (reasonCode != null) payload.put("reasonCode", reasonCode);
        restTemplate.postForEntity(URI.create(url), new HttpEntity<>(payload, headers), String.class);
    }

    /**
     * §9.5 remark gate: {@code GET /internal/v1/submissions/{id}} — returns
     * {@code {submissionId, examId, status, version}}; 404 propagates as
     * {@link HttpClientErrorException.NotFound}.
     */
    public Map<String, Object> submissionDetail(UUID submissionId) {
        String url = submissionBaseUrl + "/internal/v1/submissions/" + submissionId;
        SignedServiceRequest signed = ServiceRequestSigner.sign(
            secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(url),
            HttpMethod.GET, new HttpEntity<>(headers),
            new ParameterizedTypeReference<Map<String, Object>>() { });
        return res.getBody() == null ? Map.of() : res.getBody();
    }

    /**
     * §12 reconcile feed: {@code GET /internal/v1/submissions?status=&updatedBefore=&cursor=&limit=}
     * Returns {@code {items, nextCursor}} — {@code nextCursor} empty means done.
     */
    public Map<String, Object> listSubmissions(String status, Instant updatedBefore,
            String cursor, int limit) {
        return listSubmissions(status, updatedBefore, null, cursor, limit);
    }

    /**
     * Same feed with an optional {@code examId} filter — used by the §9.4
     * export guard to count an exam's non-FINALIZED submissions (E00 task 2).
     */
    public Map<String, Object> listSubmissions(String status, Instant updatedBefore,
            UUID examId, String cursor, int limit) {
        StringBuilder url = new StringBuilder(submissionBaseUrl + "/internal/v1/submissions");
        java.util.List<String> params = new java.util.ArrayList<>();
        if (status != null && !status.isBlank()) {
            params.add("status=" + URLEncoder.encode(status, StandardCharsets.UTF_8));
        }
        if (updatedBefore != null) {
            params.add("updatedBefore=" + URLEncoder.encode(updatedBefore.toString(), StandardCharsets.UTF_8));
        }
        if (examId != null) {
            params.add("examId=" + examId);
        }
        if (cursor != null && !cursor.isBlank()) {
            params.add("cursor=" + URLEncoder.encode(cursor, StandardCharsets.UTF_8));
        }
        params.add("limit=" + limit);
        url.append('?').append(String.join("&", params));
        SignedServiceRequest signed = ServiceRequestSigner.sign(
            secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(url.toString()),
            HttpMethod.GET, new HttpEntity<>(headers),
            new ParameterizedTypeReference<Map<String, Object>>() { });
        return res.getBody() == null ? Map.of("items", List.of(), "nextCursor", "")
            : res.getBody();
    }

    /**
     * §4.1/§4.2: presigned GET (5 min) for the submission's current ANONYMIZED
     * file, used by review detail. Returns {@code {url, expiresAt}} or null when
     * the file is not ready (409 FILE_NOT_READY) or absent (404).
     */
    public Map<String, Object> anonymizedFileAccess(UUID submissionId) {
        String url = submissionBaseUrl + "/internal/v1/submissions/" + submissionId + "/files/ANONYMIZED/access";
        SignedServiceRequest signed = ServiceRequestSigner.sign(
            secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        try {
            ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(url),
                HttpMethod.POST, new HttpEntity<>(headers),
                new ParameterizedTypeReference<Map<String, Object>>() { });
            return res.getBody();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 404 || e.getStatusCode().value() == 409) {
                return null;
            }
            throw e;
        }
    }

    /**
     * T20 sync fallback: {@code POST /internal/v1/submissions/{id}/finalize}.
     * Idempotent — replay on an already-FINALIZED submission returns 200.
     */
    public void finalizeSubmission(UUID submissionId, Instant finalizedAt) {
        String url = submissionBaseUrl + "/internal/v1/submissions/" + submissionId + "/finalize";
        SignedServiceRequest signed = ServiceRequestSigner.sign(
            secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        if (finalizedAt != null) payload.put("finalizedAt", finalizedAt.toString());
        restTemplate.postForEntity(URI.create(url), new HttpEntity<>(payload, headers), String.class);
    }

    /**
     * §9.2 finalize snapshot: {@code GET /internal/v1/submissions/{id}/identity}}
     * → {@code {candidateId,candidateNumber,fullName,className,pseudonym}}.
     * 404 propagates as {@link HttpClientErrorException.NotFound}.
     */
    public Map<String, Object> submissionIdentity(UUID submissionId) {
        String url = identityBaseUrl + "/internal/v1/submissions/" + submissionId + "/identity";
        SignedServiceRequest signed = ServiceRequestSigner.sign(
            secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(url),
            HttpMethod.GET, new HttpEntity<>(headers),
            new ParameterizedTypeReference<Map<String, Object>>() { });
        return res.getBody() == null ? Map.of() : res.getBody();
    }

    /**
     * §9.4/§9.5.6 results join: {@code POST /internal/v1/pseudonyms/lookup}
     * → {@code {items:[{submissionId,pseudonym}]}}. Trả về map submissionId→phách;
     * rỗng khi Identity lỗi (results vẫn trả snapshot lõi).
     */
    public Map<UUID, String> pseudonymLookup(java.util.Collection<UUID> submissionIds) {
        Map<UUID, String> out = new java.util.HashMap<>();
        if (submissionIds == null || submissionIds.isEmpty()) return out;
        String url = identityBaseUrl + "/internal/v1/pseudonyms/lookup";
        SignedServiceRequest signed = ServiceRequestSigner.sign(
            secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        try {
            ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(url),
                HttpMethod.POST, new HttpEntity<>(Map.of("submissionIds",
                    new java.util.ArrayList<>(submissionIds)), headers),
                new ParameterizedTypeReference<Map<String, Object>>() { });
            Map<String, Object> resBody = res.getBody();
            Object items = resBody == null ? null : resBody.get("items");
            if (items instanceof List<?> l) {
                for (Object o : l) {
                    if (o instanceof Map<?, ?> m) {
                        Object sid = m.get("submissionId");
                        Object pseudonym = m.get("pseudonym");
                        if (sid != null) {
                            out.put(sid instanceof UUID u ? u : UUID.fromString(String.valueOf(sid)),
                                pseudonym == null ? null : String.valueOf(pseudonym));
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Pseudonym lookup failed — results return core columns only", e);
        }
        return out;
    }

    /** Identity purge — deletes pseudonym + submission_binding. */
    public void purgeIdentity(UUID resultId, UUID submissionId) {
        delete(identityBaseUrl + "/internal/v1/identity/submissions/" + submissionId + "/pseudonym",
            idempotencyKey(resultId), "identity");
    }

    private void delete(String url, String idempotencyKey, String target) {
        SignedServiceRequest signed = ServiceRequestSigner.sign(
            secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        headers.set("Idempotency-Key", idempotencyKey);
        try {
            ResponseEntity<String> res = restTemplate.exchange(URI.create(url),
                HttpMethod.DELETE, new HttpEntity<>(headers), String.class);
            log.debug("Purge {} for {} -> {}", target, url, res.getStatusCode());
        } catch (HttpClientErrorException.NotFound e) {
            log.debug("Purge {} target already gone (404) — treating as DONE", target);
        }
    }

    private static String idempotencyKey(UUID resultId) {
        return resultId + ":retention:v1";
    }

    private static String trim(String url) {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
