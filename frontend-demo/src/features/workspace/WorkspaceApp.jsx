import { useCallback, useRef, useState } from "react";
import "../../App.css";
import "../../template.css";
import "../../rubric.css";
import "../../grading-workspace.css";
import "../../sidebar-bottom.css";
import Header from "../../components/workspace/Header";
import Login from "../auth/Login";
import OfficePage from "../office/OfficePage";
import { CreateModal, SetupExam } from "../office/OfficeDialogs";
import Finalize from "../office/FinalizePage";
import OfficeExam from "../office/OfficeExamPage";
import OfficeHome from "../office/OfficeHomePage";
import TemplateEditor from "../office/TemplateEditorModal";
import TemplateList from "../office/TemplateListPage";
import GraderPage from "../grader/GraderPage";
import GraderHome from "../grader/GraderHomePage";
import Grading from "../grader/GradingPage";
import PaperList from "../grader/PaperListPage";
import CouncilPage from "../council/CouncilPage";
import CouncilDecision from "../council/CouncilDecisionPage";
import CouncilExam from "../council/CouncilExamPage";
import CouncilHome from "../council/CouncilHomePage";
import useExamWorkspace from "./model/useExamWorkspace";
const accessTypes = {
  office: { apiRole: "EXAM_OFFICE", title: "Phòng khảo thí" },
  council: { apiRole: "COUNCIL", title: "Hội đồng chấm thi" },
  grader: { apiRole: "GRADER", title: "Giám khảo" },
};
/** Application shell. Feature state lives in model/, shared markup in components/. */
export default function WorkspaceApp() {
  const workspace = useExamWorkspace();
  const [creatingTemplate, setCreatingTemplate] = useState(false);
  const [gradingAssignment, setGradingAssignment] = useState(null);
  const [councilReview, setCouncilReview] = useState(null);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(false);
  const [gradingToolbar, setGradingToolbar] = useState({
    disabled: false,
    completed: false,
    canReport: false,
  });
  const gradingActionRef = useRef({});
  const councilActionRef = useRef({});
  const [, setCouncilToolbarRevision] = useState(0);
  const {
    authToken,
    authReady,
    role,
    page,
    creating,
    configuring,
    selectedExamId,
    exams,
    selectedExam,
    submissions,
    reviews,
    results,
    templates,
    apiError,
    loading,
    revision,
    user,
    login,
    logout,
    createExam,
    exportResults,
    createTemplate,
    deleteTemplate,
    registerGrader,
    openExam,
    setPage,
    setCreating,
    setConfiguring,
    refreshExam,
  } = workspace;
  const updateGradingToolbar = useCallback((next) => {
    setGradingToolbar((current) => {
      const merged = { ...current, ...next };
      return current.disabled === merged.disabled &&
        current.completed === merged.completed &&
        current.canReport === merged.canReport
        ? current
        : merged;
    });
  }, []);
  // A final rendering guard: async responses for a previous exam must never
  // leak into the table of the currently selected exam.
  const visibleSubmissions = submissions.filter(
    (submission) =>
      !selectedExam?.examId || submission.examId === selectedExam.examId,
  );
  const gradingSubmissionBlocked = visibleSubmissions.some(
    (submission) =>
      submission.submissionId === gradingAssignment?.submissionId &&
      submission.status === "REVIEW_REQUIRED",
  );
  const noExamView = (
    <>
      <Header crumb="DỮ LIỆU KỲ THI" title="Chưa có kỳ thi" />
      <main className="content">
        <section className="table-box">
          <h2>Chưa có dữ liệu để hiển thị</h2>
          <p>
            Danh sách kỳ thi sẽ xuất hiện tại đây khi máy chủ có dữ liệu phù hợp
            với quyền của bạn.
          </p>
        </section>
      </main>
    </>
  );
  let view =
    !selectedExam && role !== "office" ? (
      noExamView
    ) : role === "office" ? (
      <OfficePage
        page={page}
        home={
          <OfficeHome
            exams={exams}
            open={openExam}
            create={() => setCreating(true)}
          />
        }
        final={
          <Finalize
            back={() => setPage("exam")}
            submissions={visibleSubmissions}
            refresh={refreshExam}
          />
        }
        templates={
          <TemplateList
            templates={templates}
            create={() => setCreatingTemplate(true)}
            remove={deleteTemplate}
          />
        }
        exam={
          <OfficeExam
            exam={selectedExam}
            back={() => setPage("home")}
            finalize={() => setPage("final")}
            exportResults={exportResults}
            configure={() => setConfiguring(true)}
            revision={revision}
            submissions={visibleSubmissions}
            reviews={reviews}
            results={results}
            refresh={refreshExam}
          />
        }
      />
    ) : role === "grader" ? (
      <GraderPage
        page={page}
        home={
          <GraderHome
            exams={exams}
            user={user}
            open={(examId) => openExam(examId, "papers")}
          />
        }
        papers={
          <PaperList
            exam={selectedExam}
            submissions={visibleSubmissions}
            back={() => setPage("home")}
            grade={(assignment) => {
              setGradingToolbar({
                disabled: false,
                completed: false,
                canReport: false,
              });
              setGradingAssignment(assignment);
              setPage("grade");
            }}
          />
        }
        grading={
          <Grading
            assignment={gradingAssignment}
            submissionStatus={visibleSubmissions.find(
              (submission) => submission.submissionId === gradingAssignment?.submissionId,
            )?.status ?? gradingAssignment?.status}
            back={() => {
              setGradingToolbar({
                disabled: false,
                completed: false,
                canReport: false,
              });
              setPage("papers");
            }}
            onCompleted={refreshExam}
            actionRef={gradingActionRef}
            onToolbarChange={updateGradingToolbar}
          />
        }
      />
    ) : page === "decision" ? (
      <CouncilDecision
        review={councilReview}
        back={() => setPage("exam")}
        completed={() => {
          refreshExam();
          setPage("exam");
        }}
        actionRef={councilActionRef}
        onToolbarChange={() => setCouncilToolbarRevision((value) => value + 1)}
      />
    ) : (
      <CouncilPage
        page={page}
        home={<CouncilHome exams={exams} open={openExam} />}
        exam={
          <CouncilExam
            exam={selectedExam}
            submissions={visibleSubmissions}
            reviews={reviews}
            back={() => setPage("home")}
            grade={(review) => {
              setCouncilReview(review);
              setPage("decision");
            }}
            refresh={refreshExam}
          />
        }
        grading={
          <Grading back={() => setPage("exam")} actionRef={gradingActionRef} />
        }
      />
    );
  if (!authReady)
    return <div className="api-state">Đang xác thực phiên đăng nhập…</div>;
  if (!authToken || !role)
    return <Login onLogin={login} onRegister={registerGrader} />;
  return (
    <div className={`app ${sidebarCollapsed ? "sidebar-collapsed" : ""}`}>
      <aside>
        <button
          className="sidebar-toggle"
          onClick={() => setSidebarCollapsed((collapsed) => !collapsed)}
          title={sidebarCollapsed ? "Mở rộng thanh bên" : "Thu gọn thanh bên"}
        >
          {sidebarCollapsed ? "›" : "‹"}
        </button>
        <p className="side-label">KHÔNG GIAN LÀM VIỆC</p>
        <nav>
          {role === "office" ? (
            <>
              <button
                className={page === "templates" ? "" : "active"}
                onClick={() => setPage("home")}
              >
                Kỳ thi
              </button>
              <button
                className={page === "templates" ? "active" : ""}
                onClick={() => setPage("templates")}
              >
                Quản lý mẫu giấy thi
              </button>
            </>
          ) : (
            <button className="active">{accessTypes[role].title}</button>
          )}
        </nav>
        {role === "grader" && page === "grade" && (
          <div className="grading-sidebar-actions">
            <b>THAO TÁC CHẤM</b>
            <button onClick={() => gradingActionRef.current.back?.()}>
              ← Quay lại danh sách
            </button>
            <button
              onClick={() => gradingActionRef.current.saveDraft?.()}
              disabled={gradingToolbar.disabled || gradingSubmissionBlocked}
            >
              ▣ Lưu nháp
            </button>
            <button
              className="complete"
              onClick={() => gradingActionRef.current.complete?.()}
              disabled={gradingToolbar.disabled || gradingSubmissionBlocked}
            >
              {gradingToolbar.completed
                ? "✓ Đã hoàn thành"
                : "✓ Hoàn thành lượt chấm"}
            </button>
            <button
              className="report"
              onClick={() => gradingActionRef.current.report?.()}
              disabled={gradingToolbar.completed || gradingSubmissionBlocked}
            >
              ⚑ Báo cáo vấn đề
            </button>
          </div>
        )}
        {role === "council" && page === "decision" && (
          <div className="grading-sidebar-actions council-actions">
            <b>ĐỐI CHIẾU LƯỢT CHẤM</b>
            <button onClick={() => councilActionRef.current.back?.()}>
              ← Danh sách review
            </button>
            {(councilActionRef.current.attempts ?? []).map((attempt, index) => (
              <button
                key={attempt.attemptId}
                className={
                  councilActionRef.current.mode === "compare" &&
                  councilActionRef.current.activeAttempt === index
                    ? "complete"
                    : ""
                }
                onClick={() => councilActionRef.current.showAttempt?.(index)}
              >
                Xem điểm {attempt.label ?? `GK${index + 1}`} ·{" "}
                {Number(attempt.totalScore).toFixed(2)}
              </button>
            ))}
            <button
              className={
                councilActionRef.current.mode === "final" ? "complete" : ""
              }
              onClick={() => councilActionRef.current.enterFinal?.()}
            >
              ✎ Nhập điểm cuối
            </button>
            {councilActionRef.current.mode === "final" && (
              <button
                className="report"
                onClick={() => councilActionRef.current.saveFinal?.()}
                disabled={
                  councilActionRef.current.saving ||
                  !councilActionRef.current.canSave
                }
              >
                {councilActionRef.current.saving
                  ? "Đang lưu..."
                  : "✓ Chốt điểm"}
              </button>
            )}
          </div>
        )}
        <div className="profile">
          <span className="avatar">
            {role === "grader" ? "LH" : role === "council" ? "PM" : "NT"}
          </span>
          <div>
            <b>
              {user?.fullName ??
                (role === "grader"
                  ? "Giám khảo"
                  : role === "council"
                    ? "Hội đồng chấm thi"
                    : "Phòng khảo thí")}
            </b>
            <small>
              {role === "grader"
                ? "Giám khảo"
                : role === "council"
                  ? "Chủ tịch Hội đồng"
                  : "Phòng khảo thí"}
            </small>
          </div>
          <button className="logout" onClick={logout}>
            Đăng xuất
          </button>
        </div>
      </aside>
      <div className="main">{view}</div>
      {loading && <div className="api-state">Đang kết nối API…</div>}
      {apiError && <div className="api-state warning">{apiError}</div>}
      {creating && (
        <CreateModal
          templates={templates}
          onCreated={createExam}
          close={() => setCreating(false)}
        />
      )}
      {creatingTemplate && (
        <TemplateEditor
          onCreated={createTemplate}
          close={() => setCreatingTemplate(false)}
        />
      )}
      {configuring && (
        <SetupExam
          examId={selectedExamId}
          initialTemplateId={selectedExam?.templateId}
          examStatus={selectedExam?.status}
          templates={templates}
          close={() => setConfiguring(false)}
          refresh={refreshExam}
        />
      )}
    </div>
  );
}
