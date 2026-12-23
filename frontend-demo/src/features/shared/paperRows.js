const submissionStatusLabel = {
  UPLOADING: "Đang tải lên",
  UPLOADED: "Đã tải lên",
  VALIDATING: "Đang kiểm tra",
  ANONYMIZING: "Đang phách",
  GRADING: "Đang chấm",
  READY_FOR_GRADING: "Sẵn sàng chấm",
  REVIEW_REQUIRED: "Cần xử lý",
  COMPLETED: "Đã chấm",
  FINALIZED: "Đã chốt điểm",
  FAILED: "Xử lý lỗi",
};

export const submissionStatusText = (status) =>
  submissionStatusLabel[status] ?? "Chưa xác định";

export const paperRows = (submissions) => submissions.map((submission) => [
  submission.pseudonym ?? submission.pseudonymValue ?? "—",
  submission.totalScore?.toFixed?.(2) ?? "—",
  submission.assignmentStatus === "COMPLETED"
    ? "Đã hoàn thành"
    : submissionStatusText(submission.status),
]);
