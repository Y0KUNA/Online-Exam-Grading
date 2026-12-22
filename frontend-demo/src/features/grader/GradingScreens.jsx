import { useEffect, useState } from "react";
import { gradingApi } from "../../api/index.js";
import Button from "../../components/Button";
import Modal from "../../components/Modal";
import Table from "../../components/Table";
import Status from "../../components/Status";
import Header from "../../components/workspace/Header";
import { paperRows } from "../shared/paperRows";

function GraderHome({ exams, open, user }) {
  const assignedCount = exams.reduce(
    (total, exam) => total + Number(exam.submitted ?? 0),
    0,
  );
  return (
    <>
      <Header crumb="GIÁM KHẢO · BÀI ĐƯỢC PHÂN CÔNG" title="Kỳ thi cần chấm">
        <span className="user">
          {user?.fullName ?? "Giám khảo"}
          <br />
          <small>Giám khảo</small>
        </span>
      </Header>
      <main className="content">
        <div className="welcome">
          <div>
            <h2>Chào giám khảo {user?.fullName ?? ""}</h2>
            <p>
              Bạn có <b>{assignedCount} bài làm</b> được phân công trong{" "}
              {exams.length} kỳ thi.
            </p>
          </div>
          <small>
            Kỳ thi được phân công
            <br />
            <b>{exams.length}</b>
          </small>
        </div>
        {exams.map((exam) => {
          const count = Number(exam.submitted ?? 0);
          return (
            <button
              className="assigned"
              key={exam.examId}
              onClick={() => open(exam.examId)}
            >
              <div>
                <p className="exam-id">{exam.id}</p>
                <h2>{exam.name}</h2>
                <p>
                  <span className="exam-subject">{exam.subject}</span> · Kỳ thi
                  lúc {exam.time}
                </p>
              </div>
              <div>
                <b>{count.toString().padStart(2, "0")}</b>
                <span>bài được giao</span>　→
              </div>
            </button>
          );
        })}
      </main>
    </>
  );
}
function PaperList({ exam, submissions, back, grade }) {
  const papers = paperRows(submissions);
  const completedCount = papers.filter((row) => row[2] === "Đã chấm").length;
  return (
    <>
      <Header crumb="GIÁM KHẢO / KỲ THI" title="Bài làm được phân công">
        <Button className="secondary" onClick={back}>
          ← Kỳ thi của tôi
        </Button>
      </Header>
      <main className="content">
        <div className="detail">
          <div>
            <p className="exam-id">{exam.id}</p>
            <h2>{exam.name}</h2>
            <p>
              <span className="exam-subject">{exam.subject}</span> · Điểm tối đa
              10
            </p>
          </div>
          <div className="badge">
            {completedCount.toString().padStart(2, "0")} /{" "}
            {papers.length.toString().padStart(2, "0")} hoàn thành
          </div>
        </div>
        <section className="table-box">
          <div className="section-head">
            <div>
              <h2>Danh sách bài làm</h2>
            </div>
            <Status>Chấm độc lập</Status>
          </div>
          <Table
            headers={["Số phách", "Tổng", "Trạng thái", ""]}
            rows={papers}
            statusAt={2}
            action={(r, index) => (
              <Button
                className="link"
                onClick={() => grade(submissions[index])}
              >
                {r[2] === "Đã chấm" ? "Xem lượt chấm" : "Bắt đầu chấm →"}
              </Button>
            )}
          />
        </section>
      </main>
    </>
  );
}
function Scan({ pseudonym, url }) {
  return (
    <div className="scan">
      <div>
        <strong>PHÁCH: {pseudonym}</strong>
      </div>
      {url ? (
        <iframe title={`Bài làm ${pseudonym}`} src={url} className="scan-pdf" />
      ) : (
        <article>
          <h3>Không có bản bài làm</h3>
          <p>Không thể lấy URL bản ẩn danh từ máy chủ.</p>
        </article>
      )}
    </div>
  );
}
function RubricPdf({ url }) {
  return (
    <div className="scan rubric-pdf-document">
      <div>
        <strong>HƯỚNG DẪN CHẤM</strong>
      </div>
      {url ? (
        <iframe title="PDF hướng dẫn chấm" src={url} className="scan-pdf" />
      ) : (
        <article>
          <h3>Chưa có PDF hướng dẫn chấm</h3>
        </article>
      )}
    </div>
  );
}
function Grading({
  back,
  assignment,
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
    if (!attemptId || status === "CONFIRMED") return;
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
      disabled: saving || status === "CONFIRMED",
      completed: status === "CONFIRMED",
      report: async () => {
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
            <h3>Nhập điểm</h3>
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
                  disabled={status === "CONFIRMED"}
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
                {status === "CONFIRMED" ? "Đã chấm" : "Đang chấm"}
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

export { GraderHome, PaperList, Scan, RubricPdf, Grading };

