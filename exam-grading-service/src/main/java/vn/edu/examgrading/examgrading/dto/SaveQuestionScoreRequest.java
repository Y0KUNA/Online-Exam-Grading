package vn.edu.examgrading.examgrading.dto;

import java.math.BigDecimal;
import java.util.List;
import vn.edu.examgrading.examgrading.dto.SaveScoresRequest.CriterionScore;

/** A single question score, compatible with the public grading contract. */
public record SaveQuestionScoreRequest(BigDecimal score, String note, Boolean needsReview,
                                       List<CriterionScore> criterionScores) { }
