package vn.edu.examgrading.examgrading.dto;

import java.util.List;
import java.util.UUID;

/** A batch of ready submissions distributed round-robin to the selected grader pool. */
public record BulkAssignmentRequest(List<UUID> submissionIds, List<UUID> graderIds) { }
