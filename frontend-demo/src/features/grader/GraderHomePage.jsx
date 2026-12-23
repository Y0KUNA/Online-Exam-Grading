import Header from "../../components/workspace/Header";
import { ExamCard } from "../office/OfficeDialogs";

export default function GraderHome({ exams, open, user }) {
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


