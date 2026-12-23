import { useEffect, useState } from "react";
import { gradingApi } from "../../api/index.js";
import Modal from "../../components/Modal";
import Table from "../../components/Table";

const assignmentStatusText = {
  ASSIGNED: "Đã phân công",
  IN_PROGRESS: "Đang chấm",
  COMPLETED: "Đã hoàn thành",
  CANCELLED: "Đã hủy",
};

const toItems = (payload) => Array.isArray(payload) ? payload : payload?.items ?? [];

export default function CouncilAssignmentModal({ examId, close }) {
  const [assignments, setAssignments] = useState([]);
  const [error, setError] = useState("");

  useEffect(() => {
    const aborter = new AbortController();
    gradingApi.listExamAssignments(examId, { signal: aborter.signal })
      .then((payload) => setAssignments(toItems(payload)))
      .catch((cause) => {
        if (cause.name !== "AbortError")
          setError(cause.message || "Không thể tải danh sách phân công.");
      });
    return () => aborter.abort();
  }, [examId]);

  return (
    <Modal title="Danh sách phân công chấm" close={close}>
      <div className="form">
        <p>Danh sách chỉ sử dụng số phách, không hiển thị thông tin thí sinh.</p>
        {error && <div className="form-error">{error}</div>}
        <Table
          headers={["Số phách", "Giám khảo", "Trạng thái phân công"]}
          rows={assignments.map((assignment) => [
            assignment.pseudonym ?? "—",
            assignment.graderName ?? "Giám khảo chưa xác định",
            assignmentStatusText[assignment.assignmentStatus] ?? "Chưa xác định",
          ])}
          statusAt={2}
        />
        {!assignments.length && !error && (
          <p className="empty-state">Chưa có phân công chấm nào.</p>
        )}
      </div>
    </Modal>
  );
}
