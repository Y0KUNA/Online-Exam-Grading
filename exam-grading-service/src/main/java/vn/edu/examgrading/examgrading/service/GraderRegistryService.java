package vn.edu.examgrading.examgrading.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.examgrading.examgrading.client.IdentityClient;
import vn.edu.examgrading.examgrading.repository.JdbcExamRepository;

/**
 * G3: per-exam grader registry ({@code exam_grader}). POST validates the user
 * through Identity {@code users/lookup} — must exist, be active, and hold the
 * GRADER role, otherwise 422 {@code GRADER_NOT_REGISTERED}.
 */
@Service
public class GraderRegistryService {
    private final JdbcExamRepository exams;
    private final IdentityClient identity;

    public GraderRegistryService(JdbcExamRepository exams, IdentityClient identity) {
        this.exams = exams;
        this.identity = identity;
    }

    public Map<String, Object> list(UUID examId) {
        List<UUID> userIds = exams.findExamGraders(examId);
        Map<UUID, IdentityClient.UserInfo> info = identity == null
            ? Map.of() : identity.usersLookup(userIds);
        List<Map<String, Object>> items = new ArrayList<>();
        for (UUID userId : userIds) {
            IdentityClient.UserInfo user = info.get(userId);
            Map<String, Object> item = new HashMap<>();
            item.put("userId", userId);
            item.put("username", user == null ? null : user.username());
            item.put("fullName", user == null ? null : user.fullName());
            items.add(item);
        }
        return Map.of("items", items);
    }

    @Transactional
    public Map<String, Object> add(UUID examId, Map<String, Object> body, UUID actorId) {
        UUID userId = uuid(body == null ? null : body.get("userId"));
        if (userId == null) throw new IllegalArgumentException("userId is required");
        IdentityClient.UserInfo user = identity == null ? null : identity.usersLookup(List.of(userId)).get(userId);
        if (user == null || !user.isActive() || !"GRADER".equals(user.role())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "GRADER_NOT_REGISTERED");
        }
        exams.addExamGrader(examId, userId, actorId);
        return Map.of("examId", examId, "userId", userId, "registered", true);
    }

    @Transactional
    public Map<String, Object> remove(UUID examId, UUID userId) {
        if (exams.removeExamGrader(examId, userId) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "GRADER_NOT_REGISTERED");
        }
        return Map.of("examId", examId, "userId", userId, "registered", false);
    }

    private static UUID uuid(Object value) {
        if (value == null) return null;
        try { return UUID.fromString(value.toString()); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("userId must be a uuid"); }
    }
}
