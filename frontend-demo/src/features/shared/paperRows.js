const submissionStatusLabel = {
  GRADING: "Đang chấm",
  READY_FOR_GRADING: "Sẵn sàng chấm",
  REVIEW_REQUIRED: "Cần xử lý",
  COMPLETED: "Đã chấm",
};

export const paperRows = (submissions) => submissions.map((submission) => [
  submission.pseudonym ?? submission.pseudonymValue ?? "—",
  submission.totalScore?.toFixed?.(2) ?? "—",
  submissionStatusLabel[submission.status] ?? submission.status ?? "Chưa chấm",
]);
