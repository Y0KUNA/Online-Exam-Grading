import Button from "../../components/Button";
import Table from "../../components/Table";
import Status from "../../components/Status";
import Header from "../../components/workspace/Header";
import { paperRows } from "../shared/paperRows";

export default function PaperList({ exam, submissions, back, grade }) {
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
                disabled={!['READY_FOR_GRADING', 'GRADING', 'COMPLETED'].includes(submissions[index]?.status)}
              >
                {submissions[index]?.status === "COMPLETED"
                  ? "Xem lượt chấm"
                  : ['READY_FOR_GRADING', 'GRADING'].includes(submissions[index]?.status)
                    ? "Bắt đầu chấm →"
                    : "Đang xử lý"}
              </Button>
            )}
          />
        </section>
      </main>
    </>
  );
}


