package vn.edu.examgrading.examgrading.client;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Batch pseudonym lookup (Identity E-08) so graders see papers anonymized. */
public interface IdentityClient {
    /** Returns submissionId → pseudonym for the given submissions (missing → absent). */
    Map<UUID, String> pseudonyms(Collection<UUID> submissionIds);

    /** G3: batch user lookup for the exam_grader registry (Identity users/lookup). */
    Map<UUID, UserInfo> usersLookup(Collection<UUID> userIds);

    /** Identity user projection — never carries password_hash. */
    record UserInfo(UUID userId, String username, String fullName, String role, boolean isActive) { }
}
