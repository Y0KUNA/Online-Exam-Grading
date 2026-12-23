import { useEffect, useState } from "react";
import { examApi } from "../../api/index.js";
import Button from "../../components/Button";
import Table from "../../components/Table";
import Header from "../../components/workspace/Header";
import Info from "../../components/workspace/ExamInfo";
import { ReplaceScanModal, RemarkModal } from "./OfficeDialogs";

export default function OfficeExam({
  exam,
  back,
  finalize,
  exportResults,
  configure,
  revision,
  submissions,
  reviews,
  results,
  refresh,
}) {
  const [uploadedCandidates, setUploadedCandidates] = useState({});
  const [uploadingCandidateId, setUploadingCandidateId] = useState(null);
  const [bulkUpload, setBulkUpload] = useState({
    uploading: false,
    current: 0,
    total: 0,
    message: "",
  });
  const [retryingSubmissionId, setRetryingSubmissionId] = useState(null);
  const [candidates, setCandidates] = useState([]);
  const [bindings, setBindings] = useState([]);
  const [candidateError, setCandidateError] = useState("");
  const [candidatesLoading, setCandidatesLoading] = useState(true);
  const [remarkingSubmission, setRemarkingSubmission] = useState(null);
  const [replacingSubmission, setReplacingSubmission] = useState(null);
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  const pageSize = 10;
  useEffect(() => {
    const aborter = new AbortController();
    setCandidatesLoading(true);
    setCandidateError("");
    Promise.all([
      examApi.listCandidates(exam.examId, { signal: aborter.signal }),
      examApi.listSubmissionBindings(exam.examId, { signal: aborter.signal }),
    ])
      .then(([candidatePayload, bindingPayload]) => {
        setCandidates(
          Array.isArray(candidatePayload)
            ? candidatePayload
            : (candidatePayload.items ?? []),
        );
        setBindings(
          Array.isArray(bindingPayload)
            ? bindingPayload
            : (bindingPayload.items ?? []),
        );
      })
      .catch((cause) => {
        if (cause.name !== "AbortError") {
          setCandidates([]);
          setCandidateError(cause.message);
        }
      })
      .finally(() => {
        if (!aborter.signal.aborted) setCandidatesLoading(false);
      });
    return () => aborter.abort();
  }, [exam.examId, revision]);
  const statusText = {
    UPLOADING: "Đang tải lên",
    UPLOADED: "Đã tải lên · chờ kiểm tra",
    VALIDATING: "Đang kiểm tra PDF",
    ANONYMIZING: "Đang ẩn danh",
    READY_FOR_GRADING: "Sẵn sàng chấm",
    GRADING: "Đang chấm",
    REVIEW_REQUIRED: "Cần xử lý",
    FAILED: "Xử lý thất bại",
    COMPLETED: "Đã chấm",
    FINALIZED: "Đã chốt",
  };
  // Review API orders OPEN/ACTION_AUTHORIZED first. Keep that first entry so
  // an older RESOLVED review cannot hide the live workflow for the same paper.
  const reviewBySubmission = (reviews ?? []).reduce((bySubmission, review) => {
    if (!bySubmission.has(review.submissionId))
      bySubmission.set(review.submissionId, review);
    return bySubmission;
  }, new Map());
  const resultBySubmission = new Map(
    (results ?? []).map((result) => [result.submissionId, result]),
  );
  const rows = candidates.map((candidate) => {
    const binding = bindings.find(
      (item) => item.candidateId === candidate.candidateId,
    );
    const submission = binding
      ? submissions.find((item) => item.submissionId === binding.submissionId)
      : null;
    const review = submission
      ? reviewBySubmission.get(submission.submissionId)
      : null;
    const result = submission
      ? resultBySubmission.get(submission.submissionId)
      : null;
    // A resolved review is audit history, not a current problem with the paper.
    const activeReview = ["OPEN", "ACTION_AUTHORIZED"].includes(review?.status);
    const issue = activeReview
      ? `${review.reasonType}: ${review.reason}`
      : (submission?.failureCode ?? "—");
    const score =
      result?.finalScore === null || result?.finalScore === undefined
        ? "—"
        : Number(result.finalScore).toFixed(2);
    return [
      candidate.candidateNumber,
      submission?.pseudonym ?? submission?.pseudonymValue ?? "—",
      candidate.fullName,
      candidate.className ?? "—",
      submission?.updatedAt
        ? new Date(submission.updatedAt).toLocaleString("vi-VN")
        : uploadedCandidates[candidate.candidateNumber]
          ? "Vừa tải lên"
          : "—",
      statusText[submission?.status] ??
        (uploadedCandidates[candidate.candidateNumber]
          ? "Đã nộp"
          : "Chưa upload bài"),
      issue,
      score,
    ];
  });
  const normalizedSearch = search.trim().toLocaleLowerCase("vi-VN");
  const visibleRows = rows
    .filter((row) =>
      !normalizedSearch ||
      row.some((value) =>
        String(value).toLocaleLowerCase("vi-VN").includes(normalizedSearch),
      ),
    )
    .sort((left, right) => Number(right[6] !== "—") - Number(left[6] !== "—"));
  const totalPages = Math.max(1, Math.ceil(visibleRows.length / pageSize));
  const currentPage = Math.min(page, totalPages);
  const firstRow = (currentPage - 1) * pageSize;
  const pagedRows = visibleRows.slice(firstRow, firstRow + pageSize);

  async function handleBulkUpload(event) {
    const files = Array.from(event.target.files || []);
    event.target.value = "";

    if (files.length === 0) {
      return;
    }

    if (!exam.templateId) {
      setCandidateError("Hãy chọn mẫu giấy thi trong Thiết lập trước khi tải bài.");
      return;
    }

    const candidatesByNumber = new Map();
    candidates.forEach((candidate) => {
      const candidateNumber = String(candidate.candidateNumber).trim();
      candidatesByNumber.set(candidateNumber, candidate);
    });

    const existingCandidateIds = new Set();
    bindings.forEach((binding) => {
      existingCandidateIds.add(binding.candidateId);
    });

    const uploadItems = [];
    const skippedFiles = [];

    files.forEach((file) => {
      const fileNameWithoutExtension = file.name.replace(/\.pdf$/i, "").trim();
      const candidate = candidatesByNumber.get(fileNameWithoutExtension);

      if (!candidate) {
        skippedFiles.push(`${file.name}: không tìm thấy số báo danh tương ứng`);
        return;
      }

      if (existingCandidateIds.has(candidate.candidateId)) {
        skippedFiles.push(`${file.name}: thí sinh này đã có bài nộp`);
        return;
      }

      uploadItems.push({ file, candidate });
    });

    if (uploadItems.length === 0) {
      setCandidateError(skippedFiles.join(". "));
      return;
    }

    const failedFiles = [];
    setCandidateError("");
    setBulkUpload({
      uploading: true,
      current: 0,
      total: uploadItems.length,
      message: "Đang chuẩn bị tải bài…",
    });

    for (let index = 0; index < uploadItems.length; index += 1) {
      const item = uploadItems[index];

      setBulkUpload({
        uploading: true,
        current: index + 1,
        total: uploadItems.length,
        message: `Đang tải ${item.file.name}`,
      });

      try {
        await examApi.uploadSubmission(exam, item.candidate, item.file, {
          templateId: exam.templateId,
        });

        setUploadedCandidates((current) => ({
          ...current,
          [item.candidate.candidateNumber]: true,
        }));
      } catch (cause) {
        failedFiles.push(`${item.file.name}: ${cause.message || "không thể tải lên"}`);
      }
    }

    const successCount = uploadItems.length - failedFiles.length;
    const messages = [`Đã tải ${successCount}/${uploadItems.length} bài.`];

    if (skippedFiles.length > 0) {
      messages.push(`Bỏ qua: ${skippedFiles.join(". ")}.`);
    }

    if (failedFiles.length > 0) {
      messages.push(`Lỗi: ${failedFiles.join(". ")}.`);
    }

    setBulkUpload({
      uploading: false,
      current: uploadItems.length,
      total: uploadItems.length,
      message: messages.join(" "),
    });

    if (failedFiles.length > 0) {
      setCandidateError(messages.join(" "));
    }

    refresh();
  }

  return (
    <>
      <Header crumb="PHÒNG KHẢO THÍ / KỲ THI" title={exam.name}>
        <Button className="secondary" onClick={back}>
          ← Danh sách kỳ thi
        </Button>
        <Button onClick={finalize}>Chốt điểm</Button>
        <Button className="secondary" onClick={configure}>
          Thiết lập
        </Button>
      </Header>
      <main className="content">
        <div className="detail">
          <div>
            <p className="exam-id">{exam.id} · ĐANG DIỄN RA</p>
            <h2>{exam.subject}</h2>
          </div>
        </div>
        <Info exam={exam} />
        <section className="table-box">
          <div className="section-head">
            <div>
              <h2>Danh sách thí sinh</h2>
              <p>
                {candidatesLoading
                  ? "Đang tải danh sách thí sinh…"
                  : `${candidates.length} thí sinh · ${exam.submitted} bài đã nộp`}{" "}
                ·{" "}
                {!exam.templateId
                  ? "Hãy chọn mẫu giấy thi trong Thiết lập trước khi tải bài."
                  : ""}
              </p>
            </div>
            <label className="upload-btn">
              ⇧ {bulkUpload.uploading ? "Đang tải hàng loạt…" : "Tải nhiều bài thi"}
              <input
                type="file"
                accept=".pdf,application/pdf"
                multiple
                disabled={
                  candidatesLoading ||
                  bulkUpload.uploading ||
                  !exam.templateId
                }
                onChange={handleBulkUpload}
              />
            </label>
          </div>
          
          {bulkUpload.message && (
            <p className={bulkUpload.uploading ? "api-state" : "success"}>
              {bulkUpload.message}
              {bulkUpload.uploading && ` (${bulkUpload.current}/${bulkUpload.total})`}
            </p>
          )}
          {candidateError && (
            <p className="form-error">
              Không thể tải danh sách thí sinh: {candidateError}
            </p>
          )}
          <div className="table-tools">
            <label className="table-search">
              <span>Tìm kiếm</span>
              <input
                type="search"
                value={search}
                onChange={(event) => {
                  setSearch(event.target.value);
                  setPage(1);
                }}
                placeholder="SBD, tên, lớp, trạng thái hoặc vấn đề"
              />
            </label>
            <span className="table-summary">
              {visibleRows.length} thí sinh{visibleRows.length !== rows.length ? ` / ${rows.length}` : ""}
            </span>
          </div>
          <Table
            headers={[
              "Số báo danh",
              "Số phách",
              "Thí sinh",
              "Lớp",
              "Thời điểm nộp",
              "Trạng thái xử lý",
              "Vấn đề",
              "Điểm",
              "",
            ]}
            rows={pagedRows}
            statusAt={5}
            issueAt={6}
            action={(row) => {
              const candidate = candidates.find(
                (item) => item.candidateNumber === row[0],
              );
              const binding = candidate
                ? bindings.find(
                    (item) => item.candidateId === candidate.candidateId,
                  )
                : null;
              const submission = binding
                ? submissions.find(
                    (item) => item.submissionId === binding.submissionId,
                  )
                : null;
              const review = submission
                ? reviewBySubmission.get(submission.submissionId)
                : null;
              const isUploading =
                uploadingCandidateId &&
                uploadingCandidateId === candidate?.candidateId;
              // Once a paper exists, only a Council-authorized review may
              // expose an office-side processing action. In particular, do
              // not offer a generic retry while a review has not been decided.
              const isCouncilActionAuthorized =
                review?.status === "ACTION_AUTHORIZED";
              const canRetry = false;
              const canOpenRemark =
                submission &&
                ["COMPLETED", "FINALIZED"].includes(submission.status);
              const canReplaceFile =
                submission?.status === "REVIEW_REQUIRED" &&
                isCouncilActionAuthorized &&
                review?.authorizedAction === "REPLACE_FILE";
              const technicalRetry =
                submission?.status === "REVIEW_REQUIRED" &&
                isCouncilActionAuthorized &&
                ["FORCE_ANONYMIZE", "REPROCESS"].includes(
                  review.authorizedAction,
                );

              if (canRetry || canReplaceFile || technicalRetry)
                return (
                  <div className="actions">
                    {canReplaceFile && (
                      <Button
                        onClick={() =>
                          setReplacingSubmission({ submission, review, candidate })
                        }
                      >
                        Thay bản scan
                      </Button>
                    )}
                    {technicalRetry && (
                      <Button
                        onClick={async () => {
                          setRetryingSubmissionId(submission.submissionId);
                          try {
                            await examApi.retryReviewProcessing(
                              submission.submissionId,
                              {
                                reviewId: review.reviewId,
                                step:
                                  review.authorizedAction === "FORCE_ANONYMIZE"
                                    ? "VALIDATE"
                                    : "ANONYMIZE",
                                force:
                                  review.authorizedAction === "FORCE_ANONYMIZE",
                              },
                            );
                            setCandidateError("");
                            refresh();
                          } catch (cause) {
                            setCandidateError(
                              cause.message ||
                                "Không thể chạy lại xử lý đã được Hội đồng duyệt.",
                            );
                          } finally {
                            setRetryingSubmissionId(null);
                          }
                        }}
                        disabled={
                          retryingSubmissionId === submission.submissionId
                        }
                      >
                        {retryingSubmissionId === submission.submissionId
                          ? "Đang xử lý…"
                          : review.authorizedAction === "FORCE_ANONYMIZE"
                            ? "Xử lý ngoại lệ mẫu"
                            : "Ẩn danh lại"}
                      </Button>
                    )}
                    {canRetry && (
                      <Button
                        className={
                          canReplaceFile || technicalRetry ? "secondary" : ""
                        }
                        disabled={
                          retryingSubmissionId === submission.submissionId
                        }
                        onClick={async () => {
                          if (
                            submission.status === "VALIDATING" &&
                            !window.confirm(
                              "Chỉ dùng khi job đã treo. Hệ thống sẽ gửi lại job validate hiện có. Tiếp tục?",
                            )
                          )
                            return;
                          setRetryingSubmissionId(submission.submissionId);
                          try {
                            await examApi.retrySubmissionValidation(
                              submission.submissionId,
                              {
                                recoverStalled:
                                  submission.status === "VALIDATING",
                              },
                            );
                            setCandidateError("");
                            refresh();
                          } catch (cause) {
                            setCandidateError(
                              cause.message ||
                                "Không thể thử lại xử lý bài thi.",
                            );
                          } finally {
                            setRetryingSubmissionId(null);
                          }
                        }}
                      >
                        {retryingSubmissionId === submission.submissionId
                          ? "Đang thử lại…"
                          : submission.status === "VALIDATING"
                            ? "Khôi phục job"
                            : "Thử lại"}
                      </Button>
                    )}
                  </div>
                );
              if (canOpenRemark)
                return (
                  <Button
                    className="secondary"
                    onClick={() => setRemarkingSubmission(submission)}
                  >
                    Mở phúc khảo
                  </Button>
                );
              if (submission) return <span>—</span>;

              return (
                <label className="upload-btn">
                  ⇧{" "}
                  {isUploading
                    ? "Đang tải…"
                    : uploadedCandidates[row[2]]
                      ? "Đã tải"
                      : !exam.templateId
                        ? "Chọn mẫu trước"
                        : "Tải bài thi"}
                  <input
                    type="file"
                    accept=".pdf,application/pdf"
                    disabled={!candidate || isUploading || !exam.templateId}
                    onChange={async (event) => {
                      const file = event.target.files?.[0];
                      if (!file || !candidate) return;

                      setUploadingCandidateId(candidate.candidateId);
                      try {
                        await examApi.uploadSubmission(exam, candidate, file, {
                          templateId: exam.templateId,
                        });
                        setUploadedCandidates((current) => ({
                          ...current,
                          [row[2]]: true,
                        }));
                        setCandidateError("");
                        refresh();
                      } catch (cause) {
                        setCandidateError(
                          cause.message || "Không thể tải lên bài thi.",
                        );
                      } finally {
                        setUploadingCandidateId(null);
                        event.target.value = "";
                      }
                    }}
                  />
                </label>
              );
            }}
          />
          {!visibleRows.length && rows.length > 0 && (
            <p className="empty-state">Không tìm thấy thí sinh phù hợp.</p>
          )}
          {visibleRows.length > pageSize && (
            <div className="pagination" aria-label="Phân trang thí sinh">
              <span>
                {firstRow + 1}–{Math.min(firstRow + pageSize, visibleRows.length)} / {visibleRows.length}
              </span>
              <div>
                <Button className="secondary" disabled={currentPage === 1} onClick={() => setPage(currentPage - 1)}>
                  ← Trước
                </Button>
                <span>Trang {currentPage}/{totalPages}</span>
                <Button className="secondary" disabled={currentPage === totalPages} onClick={() => setPage(currentPage + 1)}>
                  Sau →
                </Button>
              </div>
            </div>
          )}
        </section>
        <div className="actions bottom">
          <Button
            className="secondary"
            onClick={() => exportResults(exam)}
          >
            ⇩ Xuất kết quả kỳ thi
          </Button>
          <Button onClick={finalize}>Chốt điểm</Button>
        </div>
      </main>
      {remarkingSubmission && (
        <RemarkModal
          submission={remarkingSubmission}
          close={() => setRemarkingSubmission(null)}
          opened={refresh}
        />
      )}
      {replacingSubmission && (
        <ReplaceScanModal
          submission={replacingSubmission.submission}
          review={replacingSubmission.review}
          candidate={replacingSubmission.candidate}
          close={() => setReplacingSubmission(null)}
          refresh={refresh}
        />
      )}
    </>
  );
}


