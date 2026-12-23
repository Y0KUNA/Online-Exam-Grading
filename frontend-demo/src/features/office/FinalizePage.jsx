import { useState } from "react";
import { reviewApi } from "../../api/index.js";
import Button from "../../components/Button";
import Table from "../../components/Table";
import Header from "../../components/workspace/Header";

export default function Finalize({ back, submissions = [], refresh }) {
  const [error, setError] = useState("");
  const [summary, setSummary] = useState("");
  const [working, setWorking] = useState(false);
  const [progress, setProgress] = useState(0);
  const completed = submissions.filter(
    (submission) => submission.status === "COMPLETED",
  );
  const finalizeAll = async () => {
    setWorking(true);
    setProgress(0);
    setError("");
    setSummary("");
    const failures = [];
    for (const [index, submission] of completed.entries()) {
      try {
        await reviewApi.finalize(submission.submissionId);
      } catch (cause) {
        failures.push(
          `${submission.pseudonym ?? submission.submissionId}: ${cause.message || "Không thể chốt kết quả."}`,
        );
      }
      setProgress(index + 1);
    }
    refresh?.();
    setWorking(false);
    if (failures.length)
      setError(
        `Không thể chốt ${failures.length}/${completed.length} bài. ${failures.join(" ")}`,
      );
    else setSummary(`Đã chốt ${completed.length} bài đủ điều kiện.`);
  };
  return (
    <>
      <Header
        crumb="PHÒNG KHẢO THÍ / KỲ THI / CHỐT ĐIỂM"
        title="Chốt điểm kỳ thi"
      >
        <Button className="secondary" onClick={back}>
          ← Quay lại kỳ thi
        </Button>
      </Header>
      <main className="content">
        <div className="notice">
          <b>!</b>
          <div>
            <strong>Kiểm tra kết quả trước khi chốt</strong>
            <p>
              Các bài có chênh lệch điểm vượt ngưỡng cần được Hội đồng chấm thi
              quyết định trước khi xuất kết quả.
            </p>
          </div>
        </div>
        {error && <p className="form-error">{error}</p>}
        {summary && <p className="success">{summary}</p>}
        <section className="table-box">
          <div className="section-head">
            <h2>Bài đủ điều kiện chốt</h2>
            {completed.length > 0 && (
              <Button onClick={finalizeAll} disabled={working}>
                {working
                  ? `Đang chốt ${progress}/${completed.length} bài…`
                  : `Chốt tất cả (${completed.length} bài)`}
              </Button>
            )}
          </div>
          {completed.length === 0 ? (
            <p>Chưa có bài ở trạng thái đã chấm và không vướng review.</p>
          ) : (
            <Table
              headers={["Số phách", "Điểm"]}
              rows={completed.map((item) => [
                item.pseudonym ?? item.submissionId,
                item.totalScore ?? "—",
              ])}
            />
          )}
        </section>
      </main>
    </>
  );
}


