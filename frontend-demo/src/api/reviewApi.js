import { request } from "./client";

export const reviewApi = {
  listReviews: (examId, options) => request(`/api/v1/reviews?examId=${encodeURIComponent(examId)}`, options),
  detail: (reviewId, options) => request(`/api/v1/reviews/${reviewId}`, options),
  open: (review, options) => request("/api/v1/reviews", { ...options, method: "POST", body: review }),
  addNote: (reviewId, note, options) => request(`/api/v1/reviews/${reviewId}/notes`, { ...options, method: "POST", body: note }),
  decide: (reviewId, decision, options) => request(`/api/v1/reviews/${reviewId}/decision`, { ...options, method: "POST", body: decision }),
  finalize: (submissionId, options) => request(`/api/v1/submissions/${submissionId}/finalize`, { ...options, method: "POST" }),
};
