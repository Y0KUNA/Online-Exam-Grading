import { useEffect, useState } from "react";
import { examApi, reviewApi } from "../../api/index.js";
import Button from "../../components/Button";
import Modal from "../../components/Modal";
import Table from "../../components/Table";
import Status from "../../components/Status";
import Header from "../../components/workspace/Header";
import { RubricPdf, Scan } from "../grader/GradingScreens";
import { AssignmentModal, ExamCard, RegradeAssignmentModal, ReviewDecisionModal, ReviewNotes } from "../office/OfficeScreens";

function CouncilHome({ open, exams }) {
  const pendingReviewCount = exams.reduce(
    (total, item) => total + item.issues,
    0,
  );
  return (
    <>
      <Header crumb="HỘI ĐỒNG CHẤM THI" title="Kỳ thi cần rà soát" />
      <main className="content">
        <div className="intro">
          <div>
            <h2>Rà soát kết quả chấm</h2>
          </div>
          <div className="review-count">
            <b>{pendingReviewCount.toString().padStart(2, "0")}</b> bài cần xử
            lý
          </div>
        </div>
        <div className="exam-grid">
          {exams.map((x) => (
            <ExamCard council item={x} open={open} key={x.id} />
          ))}
        </div>
      </main>
    </>
  );
}
function CouncilExamConfigModal({ exam, close }) {
  const { examId } = exam;
  const [questions, setQuestions] = useState([]);
  const [rubrics, setRubrics] = useState([]);
  const [rubricUrl, setRubricUrl] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    const aborter = new AbortController();
    async function loadExamConfig() {
      try {
        const questionItems = await examApi.listQuestions(examId, {
          signal: aborter.signal,
        });
        const rubricItems = await examApi.listRubrics(examId, {
          signal: aborter.signal,
        });
        if (aborter.signal.aborted) return;
        const items = Array.isArray(rubricItems)
          ? rubricItems
          : (rubricItems?.items ?? []);
        setQuestions(
          Array.isArray(questionItems)
            ? questionItems
            : (questionItems?.items ?? []),
        );
        setRubrics(items);
        const active =
          items.find((item) => item.status === "ACTIVE") ?? items[0];
        if (!active?.rubricId) return;
        const source = await examApi.rubricPdf(examId, active.rubricId, {
          signal: aborter.signal,
        });
        if (!aborter.signal.aborted) setRubricUrl(source.url ?? "");
      } catch (cause) {
        if (cause.name !== "AbortError" && !aborter.signal.aborted)
          setError(cause.message || "Không thể tải thông tin kỳ thi.");
      }
    }
    loadExamConfig();
    return () => aborter.abort();
  }, [examId]);

  const renderQuestions = (items, depth = 0) =>
    items.map((item, index) => {
      const prefix = depth ? String.fromCharCode(97 + index) : index + 1;
      const children = item.children ?? [];
      return (
        <li key={item.questionId ?? item.id ?? `${depth}-${index}`}>
          <div>
            <b>
              {depth ? "Ý" : "Câu"} {prefix}
            </b>
            <span>{item.content || "Chưa có nội dung"}</span>
            {!children.length && (
              <small>{Number(item.maxScore ?? 0).toFixed(2)} điểm</small>
            )}
          </div>
          {children.length > 0 && (
            <ol className="council-question-children">
              {renderQuestions(children, depth + 1)}
            </ol>
          )}
        </li>
      );
    });

  const examTime = exam.time ?? exam.examTime ?? "—";
  const crossGrading = exam.crossGradingEnabled
    ? `${exam.graderCount ?? 2} giám khảo · ngưỡng ${Number(exam.differenceThreshold ?? 0).toFixed(2)}`
    : "Không chấm chéo";
  return (
    <Modal title="Cấu hình kỳ thi" close={close}>
      <div className="form council-config">
        <section className="council-config-summary">
          <div>
            <span>Kỳ thi</span>
            <b>{exam.name}</b>
          </div>
          <div>
            <span>Môn thi</span>
            <b>{exam.subject}</b>
          </div>
          <div>
            <span>Thời gian thi</span>
            <b>{examTime}</b>
          </div>
          <div>
            <span>Chấm chéo</span>
            <b>{crossGrading}</b>
          </div>
        </section>
        <section className="council-exam-resources">
          <div className="section-head">
            <div>
              <h2>Rubric và cấu trúc câu hỏi</h2>
              <p>
                Thông tin chỉ xem, dùng để đối chiếu khi xử lý review và chốt
                điểm.
              </p>
            </div>
            <Status>Chỉ xem</Status>
          </div>
          {error && <p className="form-error">{error}</p>}
          <div className="council-resource-grid">
            <section className="council-resource-card">
              <div>
                <h3>Hướng dẫn chấm</h3>
                <p>
                  {rubrics.find((item) => item.status === "ACTIVE")?.fileName ??
                    "Chưa có rubric PDF đang áp dụng"}
                </p>
              </div>
              {rubricUrl ? (
                <iframe title="Rubric kỳ thi" src={rubricUrl} />
              ) : (
                <p className="empty-state">
                  Chưa có tài liệu hướng dẫn chấm để hiển thị.
                </p>
              )}
            </section>
            <section className="council-resource-card">
              <div>
                <h3>Cấu trúc câu hỏi</h3>
                <p>Thang điểm và các ý chấm của kỳ thi</p>
              </div>
              {questions.length ? (
                <ol className="council-question-list">
                  {renderQuestions(questions)}
                </ol>
              ) : (
                <p className="empty-state">
                  Chưa có cấu trúc câu hỏi để hiển thị.
                </p>
              )}
            </section>
          </div>
        </section>
      </div>
    </Modal>
  );
}
function CouncilExam({ exam, submissions, reviews, back, grade, refresh }) {
  const [assigning, setAssigning] = useState(false);
  const [regradeReview, setRegradeReview] = useState(null);
  const [reviewDecision, setReviewDecision] = useState(null);
  const [viewingConfig, setViewingConfig] = useState(false);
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
  return (
    <>
      <Header crumb="HỘI ĐỒNG / KỲ THI" title="Kết quả chấm & rà soát">
        <Button className="secondary" onClick={back}>
          ← Danh sách kỳ thi
        </Button>
        <Button className="secondary" onClick={() => setViewingConfig(true)}>
          Xem cấu hình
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
            rows={rows.map((row) => row.values)}
            statusAt={graderCount + 2}
            issueAt={graderCount + 3}
            action={(_, index) =>
              rows[index].isOpenReview ? (
                <Button onClick={() => setReviewDecision(rows[index].review)}>
                  Xử lý review
                </Button>
              ) : rows[index].canAssignRegrade ? (
                <Button onClick={() => setRegradeReview(rows[index].review)}>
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
    </>
  );
}
function CouncilDecision({
  review,
  back,
  completed,
  actionRef,
  onToolbarChange,
}) {
  const [detail, setDetail] = useState(null);
  const [activeAttempt, setActiveAttempt] = useState(0);
  const [mode, setMode] = useState("compare");
  const [finalScores, setFinalScores] = useState({});
  const [reason, setReason] = useState("");
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  useEffect(() => {
    setDetail(null);
    setError("");
    setActiveAttempt(0);
    setMode("compare");
    setFinalScores({});
    if (!review?.reviewId) return undefined;
    const aborter = new AbortController();
    async function loadReviewDetail() {
      try {
        const reviewDetail = await reviewApi.detail(review.reviewId, {
          signal: aborter.signal,
        });
        const questionPayload = await examApi.listQuestions(reviewDetail.examId, {
          signal: aborter.signal,
        });
        const rubricPayload = await examApi.listRubrics(reviewDetail.examId, {
          signal: aborter.signal,
        });
        const rubrics = Array.isArray(rubricPayload)
          ? rubricPayload
          : (rubricPayload?.items ?? []);
        const activeRubric =
          rubrics.find((item) => item.status === "ACTIVE") ?? rubrics[0];
        const rubricFile = activeRubric?.rubricId
          ? await examApi.rubricPdf(
              reviewDetail.examId,
              activeRubric.rubricId,
              { signal: aborter.signal },
            )
          : null;
        if (!aborter.signal.aborted) {
          setDetail({
            ...reviewDetail,
            questions: Array.isArray(questionPayload)
              ? questionPayload
              : (questionPayload?.items ?? []),
            rubricPdfAccessUrl: rubricFile?.url ?? "",
          });
        }
      } catch (cause) {
        if (cause.name !== "AbortError" && !aborter.signal.aborted)
          setError(cause.message || "Không thể tải hồ sơ chấm.");
      }
    }
    loadReviewDetail();
    return () => aborter.abort();
  }, [review?.reviewId]);
  // The API supplies confirmed, live grader attempts. Keep this client-side
  // guard as well so a stale response can never create a ghost GK button.
  const attempts = (detail?.attempts ?? []).filter(
    (attempt) => attempt.status === "CONFIRMED",
  );
  const leaves = (items) =>
    items.flatMap((item) =>
      item.children?.length ? leaves(item.children) : [item],
    );
  const questions = leaves(detail?.questions ?? []);
  const selected = attempts[activeAttempt];
  const selectedLabel = selected?.label ?? `GK${activeAttempt + 1}`;
  const selectedScores = Object.fromEntries(
    (selected?.questionScores ?? []).map((item) => [
      item.questionId,
      item.score,
    ]),
  );
  const total = questions.reduce(
    (sum, question) =>
      sum +
      Number(
        (mode === "final" ? finalScores : selectedScores)[
          question.questionId
        ] ?? 0,
      ),
    0,
  );
  const maximum = questions.reduce(
    (sum, question) => sum + Number(question.maxScore ?? 0),
    0,
  );
  const decide = async () => {
    if (!review?.reviewId) return;
    if (!reason.trim()) {
      setError("Hãy nêu căn cứ chốt điểm.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      await reviewApi.decide(review.reviewId, {
        decisionType: "SET_FINAL_SCORE",
        finalScore: total,
        reason,
      });
      completed();
    } catch (cause) {
      setError(cause.message || "Không thể lưu quyết định.");
    } finally {
      setSaving(false);
    }
  };
  if (actionRef)
    actionRef.current = {
      back,
      attempts,
      activeAttempt,
      mode,
      showAttempt: (index) => setMode("compare") || setActiveAttempt(index),
      enterFinal: () => {
        setFinalScores((current) =>
          Object.keys(current).length ? current : selectedScores,
        );
        setMode("final");
      },
      saveFinal: decide,
      saving,
      canSave: mode === "final" && !!reason.trim(),
    };
  useEffect(() => {
    onToolbarChange?.();
  }, [detail, activeAttempt, mode, saving, reason]);
  const visibleScores = mode === "final" ? finalScores : selectedScores;
  return (
    <main className="content grading council-workspace">
      {error && <div className="form-error">{error}</div>}
      {!error && !detail && (
        <p className="empty-state">Đang tải hồ sơ chấm...</p>
      )}
      {detail && (
        <>
          <section className="score-entry-panel">
            <div>
              <h3>
                {mode === "final" ? "Điểm cuối" : `Điểm ${selectedLabel}`}
              </h3>
              <p>{detail.reason}</p>
            </div>
            <strong className="total">
              {total.toFixed(2)}
              <small>/{maximum.toFixed(2)}</small>
            </strong>
            <div className="score-entry-list">
              {questions.map((question) => (
                <label key={question.questionId}>
                  <b>{question.itemCode ?? `Câu ${question.orderNo}`}</b>
                  <input
                    type="number"
                    min="0"
                    max={question.maxScore}
                    step=".25"
                    readOnly={mode !== "final"}
                    value={visibleScores[question.questionId] ?? "0"}
                    onChange={(event) =>
                      setFinalScores((current) => ({
                        ...current,
                        [question.questionId]: event.target.value,
                      }))
                    }
                  />
                </label>
              ))}
            </div>
          </section>
          <ReviewNotes notes={detail.notes} />
          <div className="grading-documents">
            <section>
              <div className="panel-head">
                <div>
                  <h3>Bài làm đã ẩn danh</h3>
                  <p>{detail.reason}</p>
                </div>
                <Status>
                  {mode === "final" ? "Điểm cuối" : selectedLabel}
                </Status>
              </div>
              <Scan
                pseudonym={detail.submissionId}
                url={detail.anonymizedFileAccessUrl}
              />
            </section>
            <section>
              <div className="panel-head">
                <div>
                  <h3>Hướng dẫn chấm</h3>
                </div>
              </div>
              <RubricPdf url={detail.rubricPdfAccessUrl} />
            </section>
          </div>
          {mode === "final" && (
            <div className="council-reason">
              <label>
                Căn cứ chốt điểm
                <textarea
                  placeholder="Nêu căn cứ chốt điểm..."
                  value={reason}
                  onChange={(event) => setReason(event.target.value)}
                />
              </label>
              <div className="actions">
                <Button onClick={decide} disabled={saving || !reason.trim()}>
                  {saving ? "Đang ghi nhận…" : "Ghi nhận điểm Hội đồng"}
                </Button>
              </div>
            </div>
          )}
        </>
      )}
    </main>
  );
}

export { CouncilHome, CouncilExam, CouncilDecision };

