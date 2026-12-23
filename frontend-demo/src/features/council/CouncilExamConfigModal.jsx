import { useEffect, useState } from "react";
import { examApi } from "../../api/index.js";
import Modal from "../../components/Modal";
import Status from "../../components/Status";

export default function CouncilExamConfigModal({ exam, close }) {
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


