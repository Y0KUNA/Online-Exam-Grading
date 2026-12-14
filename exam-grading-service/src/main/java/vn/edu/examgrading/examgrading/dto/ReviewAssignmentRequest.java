package vn.edu.examgrading.examgrading.dto;

import java.util.UUID;

/** Assignment requested after the Council authorizes a review for regrading. */
public record ReviewAssignmentRequest(UUID graderId, String mode, UUID reviewId) { }
