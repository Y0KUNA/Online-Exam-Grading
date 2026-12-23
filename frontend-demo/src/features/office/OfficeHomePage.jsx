import Button from "../../components/Button";
import Header from "../../components/workspace/Header";
import { ExamCard } from "./OfficeDialogs";

export default function OfficeHome({ open, create, exams }) {
  return (
    <main className="content">
      <div className="intro">
        <div>
          <h2>Quản lý kỳ thi</h2>
        </div>
        <Button onClick={create}>Tạo kỳ thi mới</Button>
      </div>
      <div className="exam-grid">
        {exams.map((x) => (
          <ExamCard item={x} open={open} key={x.id} />
        ))}
      </div>
    </main>
  );
}


