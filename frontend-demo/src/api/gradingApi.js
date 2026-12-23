import { request } from "./client";

export const gradingApi = {
  listSubmissions: (examId, { cursor, ...options } = {}) => request(
    `/api/v1/exams/${examId}/submissions${cursor ? `?cursor=${encodeURIComponent(cursor)}` : ""}`,
    options,
  ),
  councilOverview: (examId, options) => request(`/api/v1/exams/${examId}/grading-overview`, options),
  listExamAssignments: (examId, options) => request(`/api/v1/exams/${examId}/assignments`, options),
  assign: (examId, payload, options) => request(`/api/v1/exams/${examId}/assignments`, { ...options, method: "POST", body: payload }),
  assignReview: (submissionId, payload, options) => request(`/api/v1/submissions/${submissionId}/assignments`, { ...options, method: "POST", body: payload }),
  listAssignments: (graderId, options) => request(`/api/v1/grading/assignments?graderId=${encodeURIComponent(graderId)}`, options),
  startAttempt: (assignmentId, options) => request(`/api/v1/grading/assignments/${assignmentId}/attempts`, { ...options, method: "POST", body: {} }),
  getAttempt: (attemptId, options) => request(`/api/v1/grading/attempts/${attemptId}`, options),
  getAttemptContext: (attemptId, options) => request(`/api/v1/grading/attempts/${attemptId}/context`, options),
  saveScores: (attemptId, scores, options) => request(`/api/v1/grading/attempts/${attemptId}/scores`, { ...options, method: "PUT", body: { scores } }),
  confirmAttempt: (attemptId, options) => request(`/api/v1/grading/attempts/${attemptId}/confirm`, { ...options, method: "POST" }),
  // A grader flag is a Result & Review concern.  The server validates that the
  // current JWT holder has an active assignment for this submission.
  reportIssue: (submissionId, reason, options) => request(`/api/v1/submissions/${submissionId}/reviews`, {
    ...options,
    method: "POST",
    body: { reasonType: "GRADER_FLAG", reason },
  }),
  finalize: (submissionId, options) => request(`/api/v1/submissions/${submissionId}/finalize`, { ...options, method: "POST" }),
};
