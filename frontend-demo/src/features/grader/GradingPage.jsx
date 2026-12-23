import { useEffect, useState } from "react";
import { gradingApi } from "../../api/index.js";
import Button from "../../components/Button";
import Modal from "../../components/Modal";
import Status from "../../components/Status";
import Scan from "./Scan";
import RubricPdf from "./RubricPdf";

export default function Grading({
  back,
  assignment,
  submissionStatus,
  onCompleted,
  actionRef,
  onToolbarChange,
}) {
  const [attemptId, setAttemptId] = useState(null);
  const [questions, setQuestions] = useState([]);
  const [fileUrl, setFileUrl] = useState("");
  const [rubricUrl, setRubricUrl] = useState("");
  const [scores, setScores] = useState({});
  const [status, setStatus] = useState("loading");
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const [incompleteQuestions, setIncompleteQuestions] = useState(null);
  const isBlocked = submissionStatus === "REVIEW_REQUIRED";
  const leaves = (items) =>
    items.flatMap((item) =>
      item.children?.length ? leaves(item.children) : [item],
    );
  const leafQuestions = leaves(questions);
  const questionLabel = (question) =>
    question.orderNo != null
      ? `Câu ${question.orderNo}`
      : (question.itemCode ?? "Câu hỏi");
  const isBlankScore = (score) =>
    score === undefined || score === null || score === "";
  useEffect(() => {
    if (!assignment?.assignmentId) return undefined;
    const aborter = new AbortController();
    setStatus("loading");
    setError("");
    async function loadAttempt() {
      try {
        const attempt = await gradingApi.startAttempt(
          assignment.assignmentId,
          { signal: aborter.signal },
        );
        const detail = await gradingApi.getAttempt(
          attempt.attemptId,
          { signal: aborter.signal },
        );
        const context = await gradingApi.getAttemptContext(
          attempt.attemptId,
          { signal: aborter.signal },
        );
        if (aborter.signal.aborted) return;
        setAttemptId(attempt.attemptId);
        setQuestions(context.questions ?? []);
        setFileUrl(context.anonymizedFileAccessUrl ?? "");
        setRubricUrl(context.rubricPdfAccessUrl ?? "");
        setScores(
          Object.fromEntries(
            (detail.scores ?? []).map((item) => [item.questionId, item.score]),
          ),
        );
        const nextStatus = detail.attempt?.status ?? attempt.status;
        setStatus(nextStatus);
        onToolbarChange?.({
          disabled: nextStatus === "CONFIRMED",
          completed: nextStatus === "CONFIRMED",
          canReport: context.submissionStatus === "GRADING",
        });
      } catch (cause) {
        if (cause.name !== "AbortError")
          setError(cause.message || "Không thể tải lượt chấm.");
      }
    }
    loadAttempt();
    return () => aborter.abort();
  }, [assignment?.assignmentId, assignment?.examId, onToolbarChange]);
  const total = leafQuestions.reduce(
    (sum, question) => sum + Number(scores[question.questionId] ?? 0),
    0,
  );
  const maximum = leafQuestions.reduce(
    (sum, question) => sum + Number(question.maxScore ?? 0),
    0,
  );
  const save = async (confirm, scoreBlanksAsZero = false) => {
    if (!attemptId || status === "CONFIRMED" || isBlocked) return;
    let confirmed = false;
    setSaving(true);
    setError("");
    onToolbarChange?.({ disabled: true, completed: false });
    try {
      await gradingApi.saveScores(
        attemptId,
        leafQuestions.map((question) => ({
          questionId: question.questionId,
          score: isBlankScore(scores[question.questionId])
            ? scoreBlanksAsZero
              ? 0
              : null
            : Number(scores[question.questionId]),
          needsReview: false,
        })),
      );
      if (confirm) {
        const result = await gradingApi.confirmAttempt(attemptId);
        setStatus(result.status);
        confirmed = result.status === "CONFIRMED";
        onToolbarChange?.({ disabled: confirmed, completed: confirmed });
        onCompleted?.();
      }
    } catch (cause) {
      setError(cause.message || "Không thể lưu điểm.");
    } finally {
      setSaving(false);
      if (!confirmed) onToolbarChange?.({ disabled: false, completed: false });
    }
  };
  const requestComplete = () => {
    if (isBlocked) return;
    const incomplete = leafQuestions.filter((question) =>
      isBlankScore(scores[question.questionId]),
    );
    if (incomplete.length) {
      setIncompleteQuestions(incomplete);
      return;
    }
    save(true);
  };
  if (actionRef)
    actionRef.current = {
      back,
      saveDraft: () => save(false),
      complete: requestComplete,
      disabled: saving || status === "CONFIRMED" || isBlocked,
      completed: status === "CONFIRMED",
      report: async () => {
        // A confirmed attempt is read-only: its scores remain available for
        // review, but the grader cannot open a new issue from that view.
        if (isBlocked || status === "CONFIRMED") return;
        const reason = window.prompt("Mô tả vấn đề cần Hội đồng xử lý:");
        if (!reason?.trim() || !assignment?.submissionId) return;
        try {
          await gradingApi.reportIssue(assignment.submissionId, reason.trim());
          onCompleted?.();
          back();
        } catch (cause) {
          setError(cause.message || "Không thể gửi báo cáo.");
        }
      },
    };
  if (!assignment)
    return (
      <main className="content">
        <p className="empty-state">Chưa chọn bài làm để chấm.</p>
      </main>
    );
  return (
    <>
      <main className="content grading">
        {status === "CONFIRMED" && (
          <div className="success">✓ Đã hoàn thành lượt chấm.</div>
        )}
        {error && <div className="form-error">{error}</div>}
        <section className="score-entry-panel">
          <div>
            <h3>{status === "CONFIRMED" ? "Kết quả lượt chấm" : "Nhập điểm"}</h3>
          </div>
          <strong className="total">
            {total.toFixed(2)}
            <small>/{maximum.toFixed(2)}</small>
          </strong>
          <div className="score-entry-list">
            {leafQuestions.map((question) => (
              <label key={question.questionId}>
                <b>{question.itemCode ?? `Câu ${question.orderNo}`}</b>
                <input
                  aria-label={`Điểm ${question.itemCode ?? question.orderNo}`}
                  type="number"
                  min="0"
                  max={question.maxScore}
                  step=".25"
                  disabled={status === "CONFIRMED" || isBlocked}
                  value={scores[question.questionId] ?? ""}
                  onChange={(event) =>
                    setScores((current) => ({
                      ...current,
                      [question.questionId]: event.target.value,
                    }))
                  }
                />
              </label>
            ))}
          </div>
        </section>
        <div className="grading-documents">
          <section>
            <div className="panel-head">
              <div>
                <h3>Bài làm</h3>
              </div>
              <Status>
                {isBlocked
                  ? "Cần xử lý"
                  : status === "CONFIRMED" ? "Đã chấm" : "Đang chấm"}
              </Status>
            </div>
            <Scan
              pseudonym={assignment.pseudonym ?? assignment.submissionId}
              url={fileUrl}
            />
          </section>
          <section>
            <div className="panel-head">
              <div>
                <h3>Hướng dẫn chấm</h3>
              </div>
            </div>
            <RubricPdf url={rubricUrl} />
          </section>
        </div>
        {!questions.length && !error && (
          <p className="empty-state">Đang tải cấu trúc câu hỏi của kỳ thi…</p>
        )}
      </main>
      {incompleteQuestions && (
        <Modal
          title="Xác nhận hoàn tất chấm"
          close={() => setIncompleteQuestions(null)}
        >
          <div className="form">
            <p>
              <b>
                {incompleteQuestions.map(questionLabel).join(", ")} chưa có
                điểm.
              </b>{" "}
              Xác nhận hoàn tất chấm? Các câu này sẽ bị chấm 0 điểm.
            </p>
            <div className="actions">
              <Button
                className="secondary"
                onClick={() => setIncompleteQuestions(null)}
              >
                Quay lại nhập điểm
              </Button>
              <Button
                onClick={() => {
                  setIncompleteQuestions(null);
                  save(true, true);
                }}
              >
                Xác nhận hoàn tất
              </Button>
            </div>
          </div>
        </Modal>
      )}
    </>
  );
}


