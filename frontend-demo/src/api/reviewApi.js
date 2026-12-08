import { request } from "./client";

export const reviewApi = {
  listReviews: (examId, options) => request(`/api/v1/reviews?examId=${encodeURIComponent(examId)}`, options),
  detail: (reviewId, options) => request(`/api/v1/reviews/${reviewId}`, options),
  openRemark: (submissionId, reason, options) => request(`/api/v1/submissions/${submissionId}/remark`, { ...options, method: "POST", body: { reason } }),
  addNote: (reviewId, note, options) => request(`/api/v1/reviews/${reviewId}/notes`, { ...options, method: "POST", body: note }),
  decide: (reviewId, decision, options) => request(`/api/v1/reviews/${reviewId}/decision`, { ...options, method: "POST", body: decision }),
  finalize: (submissionId, options) => request(`/api/v1/submissions/${submissionId}/finalize`, { ...options, method: "POST", body: { confirm: true } }),
};
