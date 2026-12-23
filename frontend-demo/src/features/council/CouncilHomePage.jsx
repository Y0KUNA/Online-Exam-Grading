import Header from "../../components/workspace/Header";
import { ExamCard } from "../office/OfficeDialogs";

export default function CouncilHome({ open, exams }) {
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


