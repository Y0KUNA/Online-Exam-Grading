import { useEffect, useState } from "react";
import { examApi, reviewApi } from "../../api/index.js";
import Button from "../../components/Button";
import Status from "../../components/Status";
import RubricPdf from "../grader/RubricPdf";
import Scan from "../grader/Scan";
import { ReviewNotes } from "../office/OfficeDialogs";

export default function CouncilDecision({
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


