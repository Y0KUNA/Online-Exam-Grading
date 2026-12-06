package vn.edu.examgrading.examgrading.dto;

import java.util.UUID;

public record SingleReviewAssignmentRequest(UUID graderId, String mode, Boolean regrade, UUID reviewId) { }
