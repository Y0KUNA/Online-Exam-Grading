import { useState } from "react";
import Button from "../../components/Button";
import Table from "../../components/Table";
import Status from "../../components/Status";
import Header from "../../components/workspace/Header";
import { paperRows } from "../shared/paperRows";

export default function PaperList({ exam, submissions, back, grade }) {
  const papers = paperRows(submissions);
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  const pageSize = 10;
  const completedCount = submissions.filter((submission) => submission.assignmentStatus === "COMPLETED").length;
  const normalizedSearch = search.trim().toLocaleLowerCase("vi-VN");
  const visiblePapers = papers
    .map((row, index) => ({ row, submission: submissions[index] }))
    .filter((item) =>
      !normalizedSearch ||
      item.row.some((value) =>
        String(value).toLocaleLowerCase("vi-VN").includes(normalizedSearch),
      ),
    );
  const totalPages = Math.max(1, Math.ceil(visiblePapers.length / pageSize));
  const currentPage = Math.min(page, totalPages);
  const firstPaper = (currentPage - 1) * pageSize;
  const pagedPapers = visiblePapers.slice(firstPaper, firstPaper + pageSize);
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
          <div className="table-tools">
            <label className="table-search">
              <span>Tìm kiếm</span>
              <input
                type="search"
                value={search}
                onChange={(event) => {
                  setSearch(event.target.value);
                  setPage(1);
                }}
                placeholder="Số phách hoặc trạng thái"
              />
            </label>
            <span className="table-summary">
              {visiblePapers.length} bài{visiblePapers.length !== papers.length ? ` / ${papers.length}` : ""}
            </span>
          </div>
          <Table
            headers={["Số phách", "Tổng", "Trạng thái", ""]}
            rows={pagedPapers.map((item) => item.row)}
            statusAt={2}
            action={(r, index) => {
              const submission = pagedPapers[index].submission;
              const assignmentCompleted = submission?.assignmentStatus === "COMPLETED";
              const canGrade = assignmentCompleted
                || ['READY_FOR_GRADING', 'GRADING', 'COMPLETED'].includes(submission?.status);
              return (
                <Button
                  className="link"
                  onClick={() => grade(submission)}
                  disabled={!canGrade}
                >
                  {assignmentCompleted
                    ? "Xem lượt chấm"
                    : ['READY_FOR_GRADING', 'GRADING'].includes(submission?.status)
                      ? "Bắt đầu chấm →"
                      : "Đang xử lý"}
                </Button>
              );
            }}
          />
          {!visiblePapers.length && papers.length > 0 && (
            <p className="empty-state">Không tìm thấy bài làm phù hợp.</p>
          )}
          {visiblePapers.length > pageSize && (
            <div className="pagination" aria-label="Phân trang bài làm">
              <span>
                {firstPaper + 1}–{Math.min(firstPaper + pageSize, visiblePapers.length)} / {visiblePapers.length}
              </span>
              <div>
                <Button className="secondary" disabled={currentPage === 1} onClick={() => setPage(currentPage - 1)}>
                  ← Trước
                </Button>
                <span>Trang {currentPage}/{totalPages}</span>
                <Button className="secondary" disabled={currentPage === totalPages} onClick={() => setPage(currentPage + 1)}>
                  Sau →
                </Button>
              </div>
            </div>
          )}
        </section>
      </main>
    </>
  );
}


