package vn.edu.examgrading.examgrading.client;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Batch pseudonym lookup (Identity E-08) so graders see papers anonymized. */
public interface IdentityClient {
    /** Returns submissionId → pseudonym for the given submissions (missing → absent). */
    Map<UUID, String> pseudonyms(Collection<UUID> submissionIds);
}
