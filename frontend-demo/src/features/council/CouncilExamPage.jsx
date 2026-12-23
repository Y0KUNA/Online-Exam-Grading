import { useState } from "react";
import Button from "../../components/Button";
import Table from "../../components/Table";
import Header from "../../components/workspace/Header";
import { AssignmentModal, RegradeAssignmentModal, ReviewDecisionModal } from "../office/OfficeDialogs";
import CouncilAssignmentModal from "./CouncilAssignmentModal";
import CouncilExamConfigModal from "./CouncilExamConfigModal";

export default function CouncilExam({ exam, submissions, reviews, back, grade, refresh }) {
  const [assigning, setAssigning] = useState(false);
  const [regradeReview, setRegradeReview] = useState(null);
  const [reviewDecision, setReviewDecision] = useState(null);
  const [viewingConfig, setViewingConfig] = useState(false);
  const [viewingAssignments, setViewingAssignments] = useState(false);
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  const pageSize = 10;
  const scoreText = (score) =>
    score === null || score === undefined ? "—" : Number(score).toFixed(2);
  const graderCount = exam.crossGradingEnabled
    ? Math.max(1, Number(exam.graderCount ?? 1))
    : 1;
  const graderScore = (submission, index) => {
    const listedScore = submission.graderScores?.[index];
    if (listedScore !== undefined)
      return scoreText(
        listedScore !== null && typeof listedScore === "object"
          ? listedScore.score
          : listedScore,
      );
    const legacyKey =
      ["graderOneScore", "graderTwoScore", "graderThreeScore"][index] ??
      `grader${index + 1}Score`;
    return scoreText(submission[legacyKey]);
  };
  const reviewReasonLabel = {
    SCORE_DIFFERENCE: "Chênh lệch điểm",
    REMARK: "Yêu cầu phúc khảo",
    GRADER_FLAG: "Giám khảo báo vấn đề",
    ANONYMIZATION: "Vấn đề ẩn danh",
  };
  // Review API orders OPEN/ACTION_AUTHORIZED first. Keep that first entry so
  // an older RESOLVED review cannot hide the live workflow for the same paper.
  const reviewBySubmission = reviews.reduce((bySubmission, review) => {
    if (!bySubmission.has(review.submissionId))
      bySubmission.set(review.submissionId, review);
    return bySubmission;
  }, new Map());
  const rows = submissions.map((submission) => {
    const review = reviewBySubmission.get(submission.submissionId);
    const hasScoreDifference = review?.reasonType === "SCORE_DIFFERENCE";
    const hasFinalScore =
      review?.finalScore !== null && review?.finalScore !== undefined;
    const requiresScoreResolution =
      hasScoreDifference && review?.status !== "RESOLVED" && !hasFinalScore;
    const isOpenReview = review?.status === "OPEN";
    const canAssignRegrade =
      review?.status === "ACTION_AUTHORIZED" &&
      review.authorizedAction === "REGRADE";
    const label = submission.pseudonym ?? submission.pseudonymValue ?? "—";
    const status = hasFinalScore
      ? "Đã chốt điểm"
      : requiresScoreResolution
        ? "Cần xử lý"
        : review?.status === "RESOLVED"
          ? "Đã giải quyết"
          : submission.status === "FAILED"
            ? "Xử lý thất bại"
            : submission.status === "GRADING"
              ? "Đang chấm"
              : submission.status === "READY_FOR_GRADING"
                ? "Sẵn sàng chấm"
                : submission.status === "REVIEW_REQUIRED"
                  ? "Cần xử lý"
                  : submission.status === "COMPLETED"
                    ? "Đã chấm"
                    : submission.status === "FINALIZED"
                      ? "Đã chốt"
                      : submission.pendingGraderCount > 0
                        ? "Đang chấm"
                        : submission.completedGraderCount > 0
                          ? "Đủ lượt chấm"
                          : "Chưa phân công";
    // Keep resolved reviews available in history/API, but do not present their
    // old reason as an outstanding issue in the work queue.
    const issue = ["OPEN", "ACTION_AUTHORIZED"].includes(review?.status)
      ? `${reviewReasonLabel[review.reasonType] ?? review.reasonType}${review.reason ? `: ${review.reason}` : ""}`
      : (submission.failureCode ?? "—");
    return {
      submission,
      review,
      hasScoreDifference,
      requiresScoreResolution,
      isOpenReview,
      canAssignRegrade,
      hasIssue: issue !== "—",
      values: [
        label,
        ...Array.from({ length: graderCount }, (_, index) =>
          graderScore(submission, index),
        ),
        scoreText(review?.finalScore ?? submission.finalScore),
        status,
        issue,
      ],
    };
  });
  const pendingReviewCount = rows.filter((row) =>
    ["OPEN", "ACTION_AUTHORIZED"].includes(row.review?.status),
  ).length;
  const normalizedSearch = search.trim().toLocaleLowerCase("vi-VN");
  const visibleRows = rows
    .filter((row) =>
      !normalizedSearch ||
      [row.values[0], row.values[graderCount + 1], row.values[graderCount + 2]]
        .some((value) => String(value).toLocaleLowerCase("vi-VN").includes(normalizedSearch)),
    )
    .sort((left, right) => Number(right.hasIssue) - Number(left.hasIssue));
  const totalPages = Math.max(1, Math.ceil(visibleRows.length / pageSize));
  const currentPage = Math.min(page, totalPages);
  const firstRow = (currentPage - 1) * pageSize;
  const pagedRows = visibleRows.slice(firstRow, firstRow + pageSize);
  return (
    <>
      <Header crumb="HỘI ĐỒNG / KỲ THI" title="Kết quả chấm & rà soát">
        <Button className="secondary" onClick={back}>
          ← Danh sách kỳ thi
        </Button>
        <Button className="secondary" onClick={() => setViewingConfig(true)}>
          Xem cấu hình
        </Button>
        <Button className="secondary" onClick={() => setViewingAssignments(true)}>
          Xem phân công
        </Button>
      </Header>
      <main className="content">
        <div className="detail">
          <div>
            <p className="exam-id">{exam.id}</p>
            <h2>{exam.name}</h2>
            <p className="exam-subject">{exam.subject}</p>
          </div>
          <div className="review-count">
            <b>{pendingReviewCount.toString().padStart(2, "0")}</b> cần xử lý
          </div>
        </div>
        <section className="table-box">
          <div className="section-head">
            <div>
              <h2>Kết quả bài thi ẩn danh</h2>
            </div>
            <div className="actions" style={{ margin: 0 }}>
              <Button onClick={() => setAssigning(true)}>Phân công chấm</Button>
            </div>
          </div>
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
                placeholder="Số phách, trạng thái hoặc vấn đề"
              />
            </label>
            <span className="table-summary">
              {visibleRows.length} bài{visibleRows.length !== rows.length ? ` / ${rows.length}` : ""}
            </span>
          </div>
          <Table
            headers={[
              "Số phách",
              ...Array.from(
                { length: graderCount },
                (_, index) => `Điểm GK${index + 1}`,
              ),
              "Điểm chốt",
              "Trạng thái bài thi",
              "Vấn đề",
              "",
            ]}
            rows={pagedRows.map((row) => row.values)}
            statusAt={graderCount + 2}
            issueAt={graderCount + 3}
            action={(_, index) =>
              pagedRows[index].isOpenReview ? (
                <Button onClick={() => setReviewDecision(pagedRows[index].review)}>
                  Xử lý review
                </Button>
              ) : pagedRows[index].canAssignRegrade ? (
                <Button onClick={() => setRegradeReview(pagedRows[index].review)}>
                  Phân công phúc khảo
                </Button>
              ) : (
                <span>—</span>
              )
            }
          />
          {!rows.length && (
            <p className="empty-state">Chưa có bài thi nào trong kỳ thi này.</p>
          )}
          {!!rows.length && !visibleRows.length && (
            <p className="empty-state">Không tìm thấy bài thi phù hợp.</p>
          )}
          {visibleRows.length > pageSize && (
            <div className="pagination" aria-label="Phân trang bài thi">
              <span>
                {firstRow + 1}–{Math.min(firstRow + pageSize, visibleRows.length)} / {visibleRows.length}
              </span>
              <div>
                <Button
                  className="secondary"
                  disabled={currentPage === 1}
                  onClick={() => setPage(currentPage - 1)}
                >
                  ← Trước
                </Button>
                <span>Trang {currentPage}/{totalPages}</span>
                <Button
                  className="secondary"
                  disabled={currentPage === totalPages}
                  onClick={() => setPage(currentPage + 1)}
                >
                  Sau →
                </Button>
              </div>
            </div>
          )}
        </section>
      </main>
      {assigning && (
        <AssignmentModal
          exam={exam}
          submissions={submissions}
          close={() => setAssigning(false)}
          refresh={refresh}
        />
      )}
      {regradeReview && (
        <RegradeAssignmentModal
          review={regradeReview}
          close={() => setRegradeReview(null)}
          refresh={refresh}
        />
      )}
      {reviewDecision && (
        <ReviewDecisionModal
          review={reviewDecision}
          close={() => setReviewDecision(null)}
          refresh={refresh}
          startRegrade={(authorized) => {
            setReviewDecision(null);
            setRegradeReview(authorized);
          }}
          startFinalScore={(selected) => {
            setReviewDecision(null);
            grade(selected);
          }}
        />
      )}
      {viewingConfig && (
        <CouncilExamConfigModal
          exam={exam}
          close={() => setViewingConfig(false)}
        />
      )}
      {viewingAssignments && (
        <CouncilAssignmentModal
          examId={exam.examId}
          close={() => setViewingAssignments(false)}
        />
      )}
    </>
  );
}


