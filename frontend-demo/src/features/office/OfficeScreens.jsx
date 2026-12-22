import { useEffect, useRef, useState } from "react";
import * as pdfjsLib from "pdfjs-dist";
import pdfWorker from "pdfjs-dist/build/pdf.worker.min.mjs?url";
import { authApi, examApi, gradingApi, reviewApi } from "../../api/index.js";
import Button from "../../components/Button";
import Modal from "../../components/Modal";
import Table from "../../components/Table";
import Header from "../../components/workspace/Header";
import Info from "../../components/workspace/ExamInfo";

pdfjsLib.GlobalWorkerOptions.workerSrc = pdfWorker;

function RubricStructureEditor({ examId, action }) {
  const [items, setItems] = useState([]);
  const [loaded, setLoaded] = useState(false);
  const nodeId = () => crypto.randomUUID();
  const normalize = (nodes) =>
    nodes.map((node) => ({
      id: nodeId(),
      content: node.content ?? "",
      maxScore: node.maxScore ?? "",
      children: normalize(node.children ?? []),
    }));
  useEffect(() => {
    let cancelled = false;
    examApi
      .listQuestions(examId)
      .then((nodes) => {
        if (!cancelled) setItems(normalize(Array.isArray(nodes) ? nodes : []));
      })
      .catch(() => {
        if (!cancelled) setItems([]);
      })
      .finally(() => {
        if (!cancelled) setLoaded(true);
      });
    return () => {
      cancelled = true;
    };
  }, [examId]);
  const change = (id, field, value, nodes = items) =>
    nodes.map((node) =>
      node.id === id
        ? { ...node, [field]: value }
        : { ...node, children: change(id, field, value, node.children) },
    );
  const appendChild = (id, nodes = items) =>
    nodes.map((node) =>
      node.id === id
        ? {
            ...node,
            children: [
              ...node.children,
              { id: nodeId(), content: "", maxScore: "", children: [] },
            ],
          }
        : { ...node, children: appendChild(id, node.children) },
    );
  const remove = (id, nodes = items) =>
    nodes
      .filter((node) => node.id !== id)
      .map((node) => ({ ...node, children: remove(id, node.children) }));
  const maximum = (node) =>
    node.children.length
      ? node.children.reduce((sum, child) => sum + maximum(child), 0)
      : Number(node.maxScore || 0);
  const toPayload = (nodes, prefix = "") =>
    nodes.map((node, index) => {
      const suffix = prefix
        ? String.fromCharCode(97 + index)
        : String(index + 1);
      const code = `${prefix}${suffix}`;
      const children = toPayload(node.children, code);
      return children.length
        ? { code, content: node.content.trim(), children }
        : {
            code,
            content: node.content.trim(),
            maxScore: Number(node.maxScore),
          };
    });
  const save = (event) => {
    event.preventDefault();
    const payload = toPayload(items);
    const invalid = (nodes) =>
      nodes.some(
        (node) =>
          !node.content ||
          (!node.children &&
            (!Number.isFinite(node.maxScore) || node.maxScore < 0)) ||
          (node.children && invalid(node.children)),
      );
    if (!payload.length || invalid(payload)) {
      action(
        () =>
          Promise.reject(
            new Error(
              "Mỗi câu/ý cần có nội dung; các ý cuối cần điểm tối đa không âm.",
            ),
          ),
        "",
      );
      return;
    }
    action(
      () => examApi.replaceQuestionTree(examId, payload),
      "Đã lưu cấu trúc rubric",
    );
  };
  const rows = (nodes, depth = 0) =>
    nodes.map((node, index) => (
      <div
        className="rubric-editor-row"
        key={node.id}
        style={{ marginLeft: `${depth * 20}px` }}
      >
        <b>
          {depth ? "Ý" : "Câu"}{" "}
          {depth ? String.fromCharCode(97 + index) : index + 1}
        </b>
        <input
          value={node.content}
          placeholder={depth ? "Nội dung ý nhỏ" : "Nội dung câu hỏi"}
          onChange={(event) =>
            setItems(change(node.id, "content", event.target.value))
          }
        />
        <input
          type="number"
          min="0"
          step=".25"
          disabled={node.children.length > 0}
          value={node.children.length ? maximum(node) : node.maxScore}
          placeholder="Điểm"
          onChange={(event) =>
            setItems(change(node.id, "maxScore", event.target.value))
          }
        />
        <button type="button" onClick={() => setItems(appendChild(node.id))}>
          Thêm ý
        </button>
        <button
          type="button"
          className="danger"
          onClick={() => setItems(remove(node.id))}
        >
          Xóa
        </button>
        {node.children.length > 0 && (
          <div className="rubric-editor-children">
            {rows(node.children, depth + 1)}
          </div>
        )}
      </div>
    ));
  return (
    <section>
      <b>Cấu trúc câu hỏi</b>
      <form className="rubric-editor" onSubmit={save}>
        {!loaded ? (
          <p>Đang tải cấu trúc rubric…</p>
        ) : (
          <>
            {rows(items)}
            <Button
              type="button"
              className="secondary"
              onClick={() =>
                setItems((current) => [
                  ...current,
                  { id: nodeId(), content: "", maxScore: "", children: [] },
                ])
              }
            >
              Thêm câu
            </Button>
            <div className="actions">
              <Button type="submit">Lưu cấu trúc rubric</Button>
            </div>
          </>
        )}
      </form>
    </section>
  );
}
function SetupExam({
  examId,
  initialTemplateId,
  examStatus,
  templates,
  close,
  refresh,
}) {
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [rubrics, setRubrics] = useState([]);
  const [rubricUrl, setRubricUrl] = useState("");
  const [selectedRubricId, setSelectedRubricId] = useState("");
  const [viewingRubric, setViewingRubric] = useState("");
  const [uploadingRubric, setUploadingRubric] = useState(false);
  const [activatingRubric, setActivatingRubric] = useState("");
  const [activatingExam, setActivatingExam] = useState(false);
  const action = async (work, ok) => {
    setError("");
    try {
      await work();
      setMessage(ok);
      refresh();
    } catch (cause) {
      setError(cause.message);
    }
  };
  const loadRubrics = async () => {
    const items = await examApi.listRubrics(examId);
    setRubrics(Array.isArray(items) ? items : []);
    return Array.isArray(items) ? items : [];
  };
  const showRubric = async (rubricId) => {
    setViewingRubric(rubricId);
    setSelectedRubricId(rubricId);
    setError("");
    try {
      const source = await examApi.rubricPdf(examId, rubricId);
      setRubricUrl(source.url);
    } catch (cause) {
      setError(cause.message || "Không thể tải PDF hướng dẫn chấm.");
    } finally {
      setViewingRubric("");
    }
  };
  useEffect(() => {
    let cancelled = false;
    examApi
      .listRubrics(examId)
      .then((items) => {
        if (!cancelled) setRubrics(Array.isArray(items) ? items : []);
      })
      .catch((cause) => {
        if (!cancelled)
          setError(cause.message || "Không thể tải danh sách rubric.");
      });
    return () => {
      cancelled = true;
    };
  }, [examId]);
  const uploadRubric = async (event) => {
    event.preventDefault();
    const file = new FormData(event.currentTarget).get("rubricPdf");
    if (!(file instanceof File) || file.size === 0) {
      setError("Hãy chọn tệp PDF hướng dẫn chấm.");
      return;
    }
    setUploadingRubric(true);
    setError("");
    try {
      const uploaded = await examApi.uploadRubricPdf(examId, file);
      await loadRubrics();
      await showRubric(uploaded.rubricId);
      setMessage("Đã tải PDF hướng dẫn chấm.");
      refresh();
    } catch (cause) {
      setError(cause.message || "Không thể tải PDF hướng dẫn chấm.");
    } finally {
      setUploadingRubric(false);
    }
  };
  const activateRubric = async (rubric) => {
    setActivatingRubric(rubric.rubricId);
    setError("");
    try {
      await examApi.activateRubric(examId, rubric.rubricId);
      await loadRubrics();
      await showRubric(rubric.rubricId);
      setMessage(`Đã kích hoạt ${rubric.fileName}.`);
      refresh();
    } catch (cause) {
      setError(cause.message || "Không thể kích hoạt rubric PDF.");
    } finally {
      setActivatingRubric("");
    }
  };
  const activateExam = async () => {
    setActivatingExam(true);
    setError("");
    try {
      await examApi.activateExam(examId);
      setMessage("Đã kích hoạt kỳ thi.");
      refresh();
    } catch (cause) {
      setError(cause.message || "Không thể kích hoạt kỳ thi.");
    } finally {
      setActivatingExam(false);
    }
  };
  return (
    <Modal title="Thiết lập kỳ thi" close={close}>
      <div className="form">
        <section>
          <b>Mẫu giấy thi</b>
          <form
            className="compact"
            onSubmit={(e) => {
              e.preventDefault();
              const templateId = new FormData(e.currentTarget).get(
                "templateId",
              );
              if (!templateId) {
                setError("Hãy chọn mẫu giấy thi.");
                return;
              }
              action(
                () => examApi.setTemplate(examId, templateId),
                "Đã cập nhật mẫu giấy thi",
              );
            }}
          >
            <label>
              Mẫu áp dụng
              <select
                name="templateId"
                required
                defaultValue={initialTemplateId ?? ""}
              >
                <option value="" disabled>
                  Chọn mẫu giấy thi
                </option>
                {templates.map((template) => (
                  <option key={template.templateId} value={template.templateId}>
                    {template.name}
                  </option>
                ))}
              </select>
            </label>
            <div className="actions">
              <Button type="submit" disabled={!templates.length}>
                Lưu mẫu giấy thi
              </Button>
            </div>
          </form>
        </section>
        <section>
          <b>Hướng dẫn chấm PDF</b>
          <form onSubmit={uploadRubric}>
            <label className="upload">
              <b>Chọn tệp PDF</b>
              <input
                name="rubricPdf"
                type="file"
                accept="application/pdf,.pdf"
                required
              />
            </label>
            <div className="actions">
              <Button type="submit" disabled={uploadingRubric}>
                {uploadingRubric ? "Đang tải lên…" : "Tải PDF"}
              </Button>
            </div>
          </form>
          {rubrics.filter((rubric) => rubric.fileName).length > 0 && (
            <div className="rubric-pdf-picker">
              <b>PDF đã tải</b>
              {rubrics
                .filter((rubric) => rubric.fileName)
                .map((rubric) => (
                  <div className="rubric-pdf-item" key={rubric.rubricId}>
                    <Button
                      type="button"
                      className={
                        rubric.rubricId === selectedRubricId ? "" : "secondary"
                      }
                      disabled={viewingRubric === rubric.rubricId}
                      onClick={() => showRubric(rubric.rubricId)}
                    >
                      {viewingRubric === rubric.rubricId
                        ? "Đang mở…"
                        : rubric.fileName}
                    </Button>
                    <span
                      className={
                        rubric.status === "ACTIVE" ? "status da-cham" : "status"
                      }
                    >
                      {rubric.status === "ACTIVE"
                        ? "Đang dùng"
                        : rubric.status === "UPLOADING"
                          ? "Đang tải"
                          : "Bản nháp"}
                    </span>
                    {rubric.status === "DRAFT" && (
                      <Button
                        type="button"
                        disabled={activatingRubric === rubric.rubricId}
                        onClick={() => activateRubric(rubric)}
                      >
                        {activatingRubric === rubric.rubricId
                          ? "Đang kích hoạt…"
                          : "Kích hoạt"}
                      </Button>
                    )}
                  </div>
                ))}
            </div>
          )}
          {rubricUrl && (
            <div className="rubric-pdf-preview">
              <div>
                <b>Xem trước hướng dẫn chấm</b>
                <Button
                  type="button"
                  className="secondary"
                  onClick={() =>
                    window.open(rubricUrl, "_blank", "noopener,noreferrer")
                  }
                >
                  Mở tab mới
                </Button>
              </div>
              <iframe title="PDF hướng dẫn chấm" src={rubricUrl} />
            </div>
          )}
        </section>
        <RubricStructureEditor examId={examId} action={action} />
        <section>
          <b>Import danh sách thí sinh (CSV)</b>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              const file = new FormData(e.currentTarget).get("file");
              if (!(file instanceof File) || file.size === 0) {
                setError("Hãy chọn tệp CSV trước khi import.");
                return;
              }
              action(
                () => examApi.importRoster(examId, file),
                "Đã import roster",
              );
            }}
          >
            <label className="upload">
              <b>Chọn tệp CSV</b>
              <input name="file" type="file" accept=".csv,text/csv" required />
            </label>
            <div className="actions">
              <Button type="submit">Import danh sách</Button>
            </div>
          </form>
        </section>
        {examStatus === "DRAFT" && (
          <section>
            <b>Kích hoạt kỳ thi</b>
            <p>
              Kỳ thi chỉ có thể kích hoạt sau khi đã thiết lập đầy đủ mẫu giấy
              thi và rubric.
            </p>
            <div className="actions">
              <Button
                type="button"
                disabled={activatingExam}
                onClick={activateExam}
              >
                {activatingExam ? "Đang kích hoạt…" : "Kích hoạt kỳ thi"}
              </Button>
            </div>
          </section>
        )}
        {message && <p className="success">{message}</p>}
        {error && <p className="form-error">{error}</p>}
      </div>
    </Modal>
  );
}
function CreateModal({ close, onCreated, templates }) {
  const [cross, setCross] = useState(true);
  const [done, setDone] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [rosterResult, setRosterResult] = useState(null);
  if (done)
    return (
      <Modal title="Tạo kỳ thi mới" close={close}>
        <div className="done">
          <b>✓</b>
          <h3>Đã tạo kỳ thi</h3>
          <p>
            Kỳ thi đang ở trạng thái nháp.{" "}
            {rosterResult
              ? `Đã import ${rosterResult.inserted} thí sinh${rosterResult.rejected ? `, ${rosterResult.rejected} dòng chưa hợp lệ` : ""}.`
              : "Bạn có thể bổ sung danh sách thí sinh và cấu hình trước khi kích hoạt."}
          </p>
          <Button onClick={close}>Hoàn tất</Button>
        </div>
      </Modal>
    );
  return (
    <Modal title="Tạo kỳ thi mới" close={close}>
      <form
        className="form"
        onSubmit={async (e) => {
          e.preventDefault();
          const form = new FormData(e.currentTarget);
          setSaving(true);
          setError("");
          try {
            const rosterFile = form.get("rosterFile");
            const result = await onCreated(
              {
                name: form.get("name"),
                subject: form.get("subject"),
                examTime: form.get("examTime"),
                gradeLevel: form.get("gradeLevel"),
                templateId: form.get("templateId") || null,
                crossGradingEnabled: cross,
                graderCount: cross ? Number(form.get("graderCount")) : 1,
                differenceThreshold: cross
                  ? Number(form.get("differenceThreshold"))
                  : 0,
              },
              rosterFile instanceof File && rosterFile.size > 0
                ? rosterFile
                : null,
            );
            setRosterResult(result);
            setDone(true);
          } catch (cause) {
            setError(cause.message);
          } finally {
            setSaving(false);
          }
        }}
      >
        <div className="form-grid">
          <label>
            Tên kỳ thi *
            <input
              name="name"
              required
              placeholder="Ví dụ: Thi kết thúc học phần"
            />
          </label>
          <label>
            Môn thi *
            <input
              name="subject"
              required
              placeholder="Chọn hoặc nhập môn thi"
            />
          </label>
          <label>
            Thời gian thi *
            <input name="examTime" required type="datetime-local" />
          </label>
          <label>
            Khối / Lớp *
            <input
              name="gradeLevel"
              required
              placeholder="Ví dụ: K66 · Lớp 01–08"
            />
          </label>
        </div>
        <section>
          <div className="switch-line">
            <div>
              <b>Cấu hình chấm chéo</b>
            </div>
            <button
              className={cross ? "switch on" : "switch"}
              type="button"
              onClick={() => setCross(!cross)}
            >
              <i />
            </button>
          </div>
          {cross && (
            <div className="form-grid compact">
              <label>
                Số lượng giám khảo
                <input
                  name="graderCount"
                  type="number"
                  min="2"
                  step="1"
                  defaultValue="2"
                  required
                />
              </label>
              <label>
                Ngưỡng chênh lệch điểm
                <input
                  name="differenceThreshold"
                  type="number"
                  defaultValue="1.00"
                  step=".25"
                />
              </label>
            </div>
          )}
        </section>
        <section className="form-grid">
          <label>
            Mẫu giấy thi
            <select name="templateId" defaultValue="">
              {templates.map((template) => (
                <option key={template.templateId} value={template.templateId}>
                  {template.name}
                </option>
              ))}
            </select>
          </label>
          <div style={{ fontSize: "11px", fontWeight: 750 }}>
            Danh sách thí sinh (CSV)
            <label className="file" htmlFor="rosterFile">
              Import roster
            </label>
            <input
              id="rosterFile"
              name="rosterFile"
              type="file"
              accept=".csv,text/csv"
            />
          </div>
        </section>
        <div className="actions">
          {error && <p className="form-error">{error}</p>}
          <Button className="secondary" onClick={close}>
            Hủy
          </Button>
          <Button type="submit" disabled={saving}>
            {saving ? "Đang tạo…" : "Tạo kỳ thi"}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
function ExamCard({ item, open, council = false }) {
  return (
    <button className="exam-card" onClick={() => open(item.examId)}>
      <div className="card-top">
        <span className="cal">
          {item.day}
          <small>{item.month}</small>
        </span>
        <div>
          <p className="exam-id">{item.id}</p>
          <h3>{item.name}</h3>
          <small className="exam-subject">{item.subject}</small>
        </div>
        <i>→</i>
      </div>
      <div className={`stats ${council ? "council" : ""}`}>
        {council ? (
          <>
            <div>
              <b>{item.graded}</b>
              <span>đã chấm</span>
            </div>
            <div className="warn">
              <b>{item.issues}</b>
              <span>cần xử lý</span>
            </div>
          </>
        ) : (
          <>
            {[
              ["thí sinh", item.candidates],
              ["đã nộp", item.submitted],
              ["đã chấm", item.graded],
              ["vấn đề mở", item.issues],
            ].map(([a, b]) => (
              <div className={a === "vấn đề mở" && b ? "warn" : ""} key={a}>
                <b>{b}</b>
                <span>{a}</span>
              </div>
            ))}
          </>
        )}
      </div>
    </button>
  );
}
function OfficeHome({ open, create, exams }) {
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
function TemplateEditor({ close, onCreated }) {
  const [file, setFile] = useState(null);
  const [step, setStep] = useState("form");
  const [cuts, setCuts] = useState([]);
  const [crops, setCrops] = useState([]);
  const [tool, setTool] = useState("cut");
  const [previewPage, setPreviewPage] = useState(1);
  const [pageCount, setPageCount] = useState(1);
  const [draft, setDraft] = useState(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const canvasRef = useRef(null);
  const activeMask = useRef(null);
  const [rendering, setRendering] = useState(false);
  useEffect(() => {
    if (step !== "mask" || !file || !canvasRef.current) return undefined;
    let cancelled = false;
    let documentTask;
    const render = async () => {
      setRendering(true);
      try {
        const data = new Uint8Array(await file.arrayBuffer());
        documentTask = pdfjsLib.getDocument({ data });
        const pdf = await documentTask.promise;
        setPageCount(pdf.numPages);
        const page = await pdf.getPage(Math.min(previewPage, pdf.numPages));
        const raw = page.getViewport({ scale: 1 });
        const scale = Math.min(1.25, 700 / raw.width);
        const viewport = page.getViewport({ scale });
        const canvas = canvasRef.current;
        if (cancelled || !canvas) return;
        canvas.width = Math.ceil(viewport.width);
        canvas.height = Math.ceil(viewport.height);
        await page.render({ canvasContext: canvas.getContext("2d"), viewport })
          .promise;
      } catch (cause) {
        if (!cancelled)
          setError(
            `Không thể xem trước PDF: ${cause.message || "lỗi không xác định"}`,
          );
      } finally {
        if (!cancelled) setRendering(false);
      }
    };
    render();
    return () => {
      cancelled = true;
      documentTask?.destroy();
    };
  }, [step, file, previewPage]);
  const startMarking = (event) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    if (!file) {
      setError("Hãy tải lên tệp PDF mẫu trước khi tiếp tục.");
      return;
    }
    setDraft({ name: data.get("name"), description: data.get("description") });
    setError("");
    setStep("mask");
  };
  const position = (event) => {
    const canvasBounds = canvasRef.current?.getBoundingClientRect();
    const bounds =
      canvasBounds?.width && canvasBounds?.height
        ? canvasBounds
        : event.currentTarget.getBoundingClientRect();
    return {
      x: Math.max(0, Math.min(1, (event.clientX - bounds.left) / bounds.width)),
      y: Math.max(0, Math.min(1, (event.clientY - bounds.top) / bounds.height)),
    };
  };
  const boundedRegion = ({ x, y, width, height }) => {
    const left = Math.max(0, Math.min(1, x));
    const top = Math.max(0, Math.min(1, y));
    return {
      x: left,
      y: top,
      width: Math.max(0, Math.min(1 - left, width)),
      height: Math.max(0, Math.min(1 - top, height)),
    };
  };
  // Persist normalized coordinates at a fixed decimal precision.  Sending raw
  // JavaScript floating-point values can make x + width marginally exceed 1
  // (for example 1.00000000000000006), which the API correctly rejects.
  const roundCoordinate = (value) =>
    Number(Math.max(0, Math.min(1, value)).toFixed(12));
  const roundedRegion = ({ x, y, width, height }) => {
    const left = roundCoordinate(x);
    const top = roundCoordinate(y);
    const right = roundCoordinate(Math.min(1, x + width));
    const bottom = roundCoordinate(Math.min(1, y + height));
    return {
      x: left,
      y: top,
      width: roundCoordinate(Math.max(0, right - left)),
      height: roundCoordinate(Math.max(0, bottom - top)),
    };
  };
  // A cut must remove an edge strip so the remaining page is still rectangular.
  // Always snap it to the nearest horizontal page boundary before persisting.
  const snapCutToPageEdge = ({ x, y, width, height }) => {
    const region = boundedRegion({ x, y, width, height });
    const right = region.x + region.width;
    if (region.x <= 1 - right) return { x: 0, y: 0, width: right, height: 1 };
    return { x: region.x, y: 0, width: 1 - region.x, height: 1 };
  };
  const beginMask = (event) => {
    if (rendering) return;
    const { x, y } = position(event);
    if (tool === "split") {
      setCrops((current) => [
        ...current.filter((split) => split.page !== previewPage),
        { id: crypto.randomUUID(), page: previewPage, x },
      ]);
      return;
    }
    const id = crypto.randomUUID();
    activeMask.current = { id, startX: x, startY: y, tool };
    event.currentTarget.setPointerCapture(event.pointerId);
    setCuts((current) => [
      ...current,
      { id, page: previewPage, x, y, width: 0, height: 0 },
    ]);
  };
  const resizeMask = (event) => {
    const active = activeMask.current;
    if (!active || !event.currentTarget.hasPointerCapture(event.pointerId))
      return;
    const { x, y } = position(event);
    const resize = (region) =>
      region.id === active.id
        ? {
            ...region,
            ...snapCutToPageEdge({
              x: Math.min(active.startX, x),
              y: Math.min(active.startY, y),
              width: Math.abs(x - active.startX),
              height: Math.abs(y - active.startY),
            }),
          }
        : region;
    setCuts((current) => current.map(resize));
  };
  const endMarking = (event) => {
    const active = activeMask.current;
    activeMask.current = null;
    if (active)
      setCuts((current) =>
        current.filter((cut) => cut.id !== active.id || cut.width > 0.005),
      );
    event.currentTarget.releasePointerCapture?.(event.pointerId);
  };
  const save = async () => {
    if (!crops.length) {
      setError("Hãy bấm để đặt ít nhất một đường chia trang.");
      return;
    }
    const savedCuts = cuts.filter((cut) => cut.width > 0.005);
    if (!savedCuts.length) {
      setError("Hãy kéo chuột để đánh dấu ít nhất một vùng cần cắt bỏ.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      await onCreated(
        {
          ...draft,
          pageWidth: 595,
          pageHeight: 842,
          cuts: savedCuts.map(({ page, ...region }) => ({
            page,
            ...roundedRegion(snapCutToPageEdge(region)),
          })),
          crops: crops.flatMap(({ page, x }) => {
            const splitX = roundCoordinate(x);
            const left = roundedRegion({
              x: 0,
              y: 0,
              width: splitX,
              height: 1,
            });
            const right = roundedRegion({
              x: splitX,
              y: 0,
              width: 1 - splitX,
              height: 1,
            });
            return [
              { page, order: page === 1 ? 4 : page * 2 - 2, ...left },
              { page, order: page === 1 ? 1 : page * 2 - 1, ...right },
            ];
          }),
        },
        file,
      );
      close();
    } catch (cause) {
      setError(cause.message || "Không thể lưu mẫu giấy thi.");
    } finally {
      setSaving(false);
    }
  };
  return (
    <Modal
      title={
        step === "form" ? "Thêm mẫu giấy thi" : "Cắt vùng thông tin trên mẫu"
      }
      close={close}
    >
      {step === "form" ? (
        <form className="form" onSubmit={startMarking}>
          <div className="form-grid">
            <label>
              Tên mẫu giấy thi *
              <input
                name="name"
                required
                placeholder="Ví dụ: Tự luận A4 - học kỳ 1"
              />
            </label>
            <label>
              Mô tả
              <input
                name="description"
                placeholder="Ví dụ: 2 trang, dùng cho môn tự luận"
              />
            </label>
          </div>
          <section>
            <div>
              <b>Tệp PDF mẫu *</b>
            </div>
            <label className="upload">
              <b>{file ? file.name : "Tải lên PDF mẫu"}</b>
              <input
                type="file"
                accept="application/pdf,.pdf"
                onChange={(event) => setFile(event.target.files?.[0] ?? null)}
              />
            </label>
          </section>
          {error && <p className="form-error">{error}</p>}
          <div className="actions">
            <Button className="secondary" onClick={close}>
              Hủy
            </Button>
            <Button type="submit">Tiếp tục đánh dấu</Button>
          </div>
        </form>
      ) : (
        <div className="template-editor">
          <div className="actions">
            <Button
              type="button"
              className={tool === "cut" ? "" : "secondary"}
              onClick={() => setTool("cut")}
            >
              Cắt bỏ vùng đánh dấu
            </Button>
            <Button
              type="button"
              className={tool === "split" ? "" : "secondary"}
              onClick={() => setTool("split")}
            >
              Đường chia trang
            </Button>
            {pageCount > 1 && (
              <>
                <Button
                  type="button"
                  className="secondary"
                  disabled={previewPage === 1}
                  onClick={() => setPreviewPage((page) => page - 1)}
                >
                  ← Mặt trước
                </Button>
                <span>
                  Mặt {previewPage}/{pageCount}
                </span>
                <Button
                  type="button"
                  className="secondary"
                  disabled={previewPage === pageCount}
                  onClick={() => setPreviewPage((page) => page + 1)}
                >
                  Mặt sau →
                </Button>
              </>
            )}
          </div>
          <div
            className="pdf-preview"
            onPointerDown={beginMask}
            onPointerMove={resizeMask}
            onPointerUp={endMarking}
          >
            <canvas ref={canvasRef} aria-label="Trang đầu PDF mẫu" />
            <span className="pdf-page-boundary" aria-hidden="true" />
            {rendering && (
              <span className="pdf-rendering">Đang dựng trang PDF…</span>
            )}
            {cuts
              .filter((cut) => cut.page === previewPage)
              .map((cut) => (
                <span
                  key={cut.id}
                  className="mask-region"
                  style={{
                    left: `${cut.x * 100}%`,
                    top: "0",
                    width: `${cut.width * 100}%`,
                    height: "100%",
                  }}
                />
              ))}
            {crops
              .filter((split) => split.page === previewPage)
              .map((split) => (
                <span
                  key={split.id}
                  className="mask-region"
                  style={{
                    left: `${split.x * 100}%`,
                    top: "0",
                    width: "0",
                    height: "100%",
                  }}
                />
              ))}
          </div>
          <div className="mask-list">
            <b>
              {tool === "cut"
                ? `${cuts.length} vùng cắt bỏ`
                : `${crops.length} đường chia`}
            </b>
            {tool === "cut"
              ? cuts.map((cut, index) => (
                  <button
                    type="button"
                    key={cut.id}
                    onClick={() =>
                      setCuts((current) =>
                        current.filter((item) => item.id !== cut.id),
                      )
                    }
                  >
                    Xóa vùng {index + 1}
                  </button>
                ))
              : crops.map((split) => (
                  <button
                    type="button"
                    key={split.id}
                    onClick={() =>
                      setCrops((current) =>
                        current.filter((item) => item.id !== split.id),
                      )
                    }
                  >
                    Xóa đường chia mặt {split.page}
                  </button>
                ))}
          </div>
          {error && <p className="form-error">{error}</p>}
          <div className="actions">
            <Button className="secondary" onClick={() => setStep("form")}>
              ← Quay lại
            </Button>
            <Button onClick={save} disabled={saving}>
              {saving ? "Đang tải lên…" : "Lưu mẫu"}
            </Button>
          </div>
        </div>
      )}
    </Modal>
  );
}
function TemplateList({ templates, create, remove }) {
  const [deleting, setDeleting] = useState(null);
  const [error, setError] = useState("");
  const destroy = async (template) => {
    if (
      !window.confirm(
        `Xóa mẫu “${template.name}”? Thao tác này không thể hoàn tác.`,
      )
    )
      return;
    setDeleting(template.templateId);
    setError("");
    try {
      await remove(template.templateId);
    } catch (cause) {
      setError(cause.message || "Không thể xóa mẫu giấy thi.");
    } finally {
      setDeleting(null);
    }
  };
  return (
    <>
      <Header
        crumb="PHÒNG KHẢO THÍ / MẪU GIẤY THI"
        title="Quản lý mẫu giấy thi"
      >
        <Button onClick={create}>Thêm mẫu giấy thi</Button>
      </Header>
      <main className="content">
        {error && <p className="form-error">{error}</p>}
        <section className="table-box">
          <Table
            headers={[
              "Tên mẫu",
              "Mô tả",
              "Kích thước",
              "Vùng cắt",
              "Ngày tạo",
              "",
            ]}
            rows={templates.map((template) => [
              template.name,
              template.description || "—",
              `${template.pageWidth} × ${template.pageHeight} pt`,
              `${template.maskCount ?? template.masks?.length ?? 0} vùng`,
              template.createdAt
                ? new Date(template.createdAt).toLocaleDateString("vi-VN")
                : "—",
            ])}
            action={(row, index) => {
              const template = templates[index];
              return (
                <Button
                  className="danger"
                  disabled={deleting === template.templateId}
                  onClick={() => destroy(template)}
                >
                  {deleting === template.templateId ? "Đang xóa…" : "Xóa"}
                </Button>
              );
            }}
          />
          {!templates.length && (
            <div className="empty-state">
              Chưa có mẫu giấy thi. Hãy thêm mẫu PDF đầu tiên của bạn.
            </div>
          )}
        </section>
      </main>
    </>
  );
}
function AssignmentModal({ exam, submissions, close, refresh }) {
  const [graders, setGraders] = useState([]);
  const [graderIds, setGraderIds] = useState([]);
  const [submissionIds, setSubmissionIds] = useState([]);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const ready = submissions.filter(
    (item) => item.status === "READY_FOR_GRADING",
  );
  const required = exam.crossGradingEnabled ? Number(exam.graderCount ?? 2) : 1;
  useEffect(() => {
    const aborter = new AbortController();
    authApi
      .listGraders({ signal: aborter.signal })
      .then((items) =>
        setGraders(Array.isArray(items) ? items : (items.items ?? [])),
      )
      .catch((cause) => {
        if (cause.name !== "AbortError")
          setError(cause.message || "Không thể tải danh sách giám khảo.");
      });
    return () => aborter.abort();
  }, []);
  const toggle = (setter, value) =>
    setter((items) =>
      items.includes(value)
        ? items.filter((item) => item !== value)
        : [...items, value],
    );
  const submit = async () => {
    if (!submissionIds.length) {
      setError("Hãy chọn ít nhất một bài đã sẵn sàng chấm.");
      return;
    }
    if (graderIds.length !== required) {
      setError(`Kỳ thi này yêu cầu chọn đúng ${required} giám khảo.`);
      return;
    }
    setSaving(true);
    setError("");
    try {
      await gradingApi.assign(exam.examId, { submissionIds, graderIds });
      refresh();
      close();
    } catch (cause) {
      setError(cause.message || "Không thể tạo phân công.");
    } finally {
      setSaving(false);
    }
  };
  return (
    <Modal title="Phân công chấm bài" close={close}>
      <div className="form assignment-form">
        <p>Chọn bài đã ẩn danh và đúng số giám khảo theo cấu hình kỳ thi.</p>
        <section>
          <b>Bài sẵn sàng chấm ({ready.length})</b>
          {!ready.length ? (
            <p className="empty-state">
              Chưa có bài nào đạt trạng thái “Sẵn sàng chấm”.
            </p>
          ) : (
            <div className="choice-list">
              {ready.map((item) => (
                <label key={item.submissionId}>
                  <input
                    type="checkbox"
                    checked={submissionIds.includes(item.submissionId)}
                    onChange={() => toggle(setSubmissionIds, item.submissionId)}
                  />{" "}
                  {item.pseudonym ?? item.submissionId}
                </label>
              ))}
            </div>
          )}
        </section>
        <section>
          <b>
            Giám khảo ({graderIds.length}/{required})
          </b>
          <div className="choice-list">
            {graders.map((grader) => (
              <label key={grader.userId}>
                <input
                  type="checkbox"
                  checked={graderIds.includes(grader.userId)}
                  onChange={() => toggle(setGraderIds, grader.userId)}
                  disabled={
                    !graderIds.includes(grader.userId) &&
                    graderIds.length >= required
                  }
                />{" "}
                {grader.fullName} <small>({grader.username})</small>
              </label>
            ))}
          </div>
          {!graders.length && !error && (
            <p className="empty-state">
              Chưa có tài khoản Giám khảo hoạt động.
            </p>
          )}
        </section>
        {error && <p className="form-error">{error}</p>}
        <div className="actions">
          <Button className="secondary" onClick={close}>
            Hủy
          </Button>
          <Button onClick={submit} disabled={saving || !ready.length}>
            {saving ? "Đang phân công…" : "Xác nhận phân công"}
          </Button>
        </div>
      </div>
    </Modal>
  );
}
function RegradeAssignmentModal({ review, close, refresh }) {
  const [graders, setGraders] = useState([]);
  const [graderId, setGraderId] = useState("");
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  useEffect(() => {
    const aborter = new AbortController();
    authApi
      .listGraders({ signal: aborter.signal })
      .then((items) =>
        setGraders(Array.isArray(items) ? items : (items.items ?? [])),
      )
      .catch((cause) => {
        if (cause.name !== "AbortError")
          setError(cause.message || "Không thể tải danh sách giám khảo.");
      });
    return () => aborter.abort();
  }, []);
  const submit = async (event) => {
    event.preventDefault();
    if (!graderId) {
      setError("Hãy chọn giám khảo chấm lại.");
      return;
    }
    if (review.status === "OPEN" && !reason.trim()) {
      setError("Hãy nêu căn cứ phân công phúc khảo.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      if (review.status === "OPEN")
        await reviewApi.decide(review.reviewId, {
          decisionType: "REGRADE",
          reason: reason.trim(),
        });
      await gradingApi.assignReview(review.submissionId, {
        reviewId: review.reviewId,
        graderId,
        mode: "SINGLE_REVIEW",
      });
      refresh();
      close();
    } catch (cause) {
      setError(cause.message || "Không thể phân công chấm lại.");
    } finally {
      setSaving(false);
    }
  };
  return (
    <Modal title="Phân công phúc khảo" close={close}>
      <form className="form" onSubmit={submit}>
        <p>
          Bài {review.submissionId} sẽ được phân công một lượt chấm phúc khảo
          độc lập.
        </p>
        {review.status === "OPEN" && (
          <label className="feedback">
            Căn cứ phân công
            <textarea
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              placeholder="Nêu căn cứ duyệt và phân công phúc khảo"
              required
            />
          </label>
        )}
        <label>
          Giám khảo
          <select
            value={graderId}
            onChange={(event) => setGraderId(event.target.value)}
            required
          >
            <option value="">Chọn giám khảo</option>
            {graders.map((grader) => (
              <option key={grader.userId} value={grader.userId}>
                {grader.fullName} ({grader.username})
              </option>
            ))}
          </select>
        </label>
        {error && <p className="form-error">{error}</p>}
        <div className="actions">
          <Button type="button" className="secondary" onClick={close}>
            Hủy
          </Button>
          <Button type="submit" disabled={saving || !graders.length}>
            {saving ? "Đang phân công…" : "Phân công phúc khảo"}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
function ReplaceScanModal({ submission, review, close, refresh }) {
  const [file, setFile] = useState(null);
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const submit = async (event) => {
    event.preventDefault();
    if (!(file instanceof File) || file.size === 0) {
      setError("Hãy chọn bản scan PDF thay thế.");
      return;
    }
    if (
      file.type &&
      file.type !== "application/pdf" &&
      !file.name.toLowerCase().endsWith(".pdf")
    ) {
      setError("Chỉ chấp nhận tệp PDF.");
      return;
    }
    if (!reason.trim()) {
      setError("Hãy nêu lý do thay bản scan.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      await examApi.replaceSubmissionFile(
        submission.submissionId,
        file,
        reason.trim(),
      );
      refresh();
      close();
    } catch (cause) {
      setError(cause.message || "Không thể thay bản scan.");
    } finally {
      setSaving(false);
    }
  };
  return (
    <Modal title="Thay bản scan bài thi" close={close}>
      <form className="form" onSubmit={submit}>
        <p>
          Thay bản scan cho bài{" "}
          {submission.pseudonym ?? submission.submissionId} theo quyết định của
          Hội đồng. Bài sẽ được kiểm tra và ẩn danh lại trước khi phân công
          chấm.
        </p>
        <label className="upload">
          <b>{file?.name ?? "Chọn bản scan PDF mới"}</b>
          <input
            type="file"
            accept="application/pdf,.pdf"
            onChange={(event) => setFile(event.target.files?.[0] ?? null)}
            required
          />
        </label>
        <label className="feedback">
          Lý do thay bản scan
          <textarea
            value={reason}
            onChange={(event) => setReason(event.target.value)}
            placeholder={review?.reason ?? "Nêu lý do thay bản scan"}
            required
          />
        </label>
        {error && <p className="form-error">{error}</p>}
        <div className="actions">
          <Button type="button" className="secondary" onClick={close}>
            Hủy
          </Button>
          <Button type="submit" disabled={saving}>
            {saving ? "Đang thay bản scan…" : "Tải lên và thay bản scan"}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
function ReviewNotes({ notes = [] }) {
  if (!notes.length) return null;
  return (
    <section className="review-notes" aria-label="Báo cáo bổ sung từ giám khảo">
      <h3>Báo cáo bổ sung từ giám khảo</h3>
      {notes.map((note, index) => (
        <article
          key={`${note.authorId ?? "unknown"}-${note.createdAt ?? index}`}
        >
          <p>{note.text}</p>
          {note.createdAt && (
            <time dateTime={note.createdAt}>
              {new Date(note.createdAt).toLocaleString("vi-VN")}
            </time>
          )}
        </article>
      ))}
    </section>
  );
}
function ReviewDecisionModal({
  review,
  close,
  refresh,
  startRegrade,
  startFinalScore,
}) {
  const [detail, setDetail] = useState(null);
  const [decisionType, setDecisionType] = useState("");
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  useEffect(() => {
    const aborter = new AbortController();
    setDetail(null);
    setDecisionType("");
    setReason("");
    setError("");
    reviewApi
      .detail(review.reviewId, { signal: aborter.signal })
      .then((next) => {
        if (aborter.signal.aborted) return;
        setDetail(next);
        setDecisionType(next.allowedDecisions?.[0] ?? "");
      })
      .catch((cause) => {
        if (cause.name !== "AbortError")
          setError(cause.message || "Không thể tải thông tin review.");
      });
    return () => aborter.abort();
  }, [review.reviewId]);
  const submit = async (event) => {
    event.preventDefault();
    if (!decisionType) {
      setError("Review này không còn quyết định khả dụng.");
      return;
    }
    if (decisionType === "SET_FINAL_SCORE") {
      startFinalScore(detail ?? review);
      return;
    }
    if (!reason.trim()) {
      setError("Hãy nêu căn cứ quyết định.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      await reviewApi.decide(review.reviewId, {
        decisionType,
        reason: reason.trim(),
      });
      if (decisionType === "REGRADE") {
        startRegrade({
          ...review,
          status: "ACTION_AUTHORIZED",
          authorizedAction: "REGRADE",
        });
      } else {
        refresh();
        close();
      }
    } catch (cause) {
      setError(cause.message || "Không thể ghi nhận quyết định.");
    } finally {
      setSaving(false);
    }
  };
  const labels = {
    DISMISS: "Bác review, tiếp tục quy trình",
    REGRADE: "Chấp thuận chấm lại",
    REPLACE_FILE: "Yêu cầu thay bản scan",
    FORCE_ANONYMIZE: "Xử lý ngoại lệ mẫu và ẩn danh",
    REPROCESS: "Xử lý lại ẩn danh",
    SET_FINAL_SCORE: "Nhập và chốt điểm Hội đồng",
  };
  const descriptions = {
    DISMISS: "Đóng review và trả bài về quy trình đang thực hiện.",
    REGRADE: "Tạo một lượt chấm lại độc lập cho bài thi.",
    REPLACE_FILE: "Yêu cầu Phòng khảo thí thay bản scan trước khi xử lý tiếp.",
    FORCE_ANONYMIZE: "Cho phép xử lý với ngoại lệ của mẫu giấy thi.",
    REPROCESS: "Yêu cầu chạy lại bước ẩn danh của bài thi.",
    SET_FINAL_SCORE: "Đối chiếu các lượt chấm và nhập điểm cuối cùng.",
  };
  return (
    <Modal title="Xử lý review" close={close}>
      <form className="form" onSubmit={submit}>
        {!detail && !error && <p>Đang tải các quyết định hợp lệ…</p>}
        {detail && (
          <>
            <p>
              <b>{detail.reasonType}</b>
              {detail.technicalCode ? ` · ${detail.technicalCode}` : ""}
            </p>
            <p>{detail.reason}</p>
            <ReviewNotes notes={detail.notes} />
            <fieldset className="decision-picker">
              <legend>Phương án xử lý</legend>
              <div>
                {detail.allowedDecisions?.map((value) => (
                  <button
                    key={value}
                    type="button"
                    className={decisionType === value ? "selected" : ""}
                    onClick={() => setDecisionType(value)}
                    aria-pressed={decisionType === value}
                  >
                    <span>
                      <b>{labels[value] ?? value}</b>
                      <small>
                        {descriptions[value] ??
                          "Ghi nhận quyết định xử lý review."}
                      </small>
                    </span>
                    <i>{decisionType === value ? "Đã chọn" : "Chọn"}</i>
                  </button>
                ))}
              </div>
            </fieldset>
            {decisionType !== "SET_FINAL_SCORE" && (
              <label className="feedback">
                Căn cứ quyết định
                <textarea
                  value={reason}
                  onChange={(event) => setReason(event.target.value)}
                  placeholder="Nêu căn cứ xử lý review"
                  required
                />
              </label>
            )}
            {decisionType === "REPLACE_FILE" && (
              <p>
                Phòng khảo thí sẽ nhận bài ở trạng thái chờ thay bản scan sau
                khi quyết định được ghi nhận.
              </p>
            )}
            {decisionType === "FORCE_ANONYMIZE" && (
              <p>
                Phòng khảo thí sẽ thực hiện lại kiểm tra với quyền ngoại lệ mẫu.
              </p>
            )}
            {decisionType === "REPROCESS" && (
              <p>Phòng khảo thí sẽ thực hiện lại bước ẩn danh.</p>
            )}
            {decisionType === "SET_FINAL_SCORE" && (
              <p>Bước tiếp theo là đối chiếu bài chấm và nhập điểm chốt.</p>
            )}
          </>
        )}
        {error && <p className="form-error">{error}</p>}
        <div className="actions">
          <Button type="button" className="secondary" onClick={close}>
            Hủy
          </Button>
          <Button type="submit" disabled={saving || !detail}>
            {saving
              ? "Đang ghi nhận…"
              : decisionType === "REGRADE"
                ? "Chọn giám khảo chấm lại"
                : decisionType === "SET_FINAL_SCORE"
                  ? "Nhập điểm Hội đồng"
                  : "Xác nhận quyết định"}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
function RemarkModal({ submission, close, opened }) {
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const submit = async (event) => {
    event.preventDefault();
    if (!reason.trim()) {
      setError("Hãy nêu lý do phúc khảo.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      await reviewApi.openRemark(submission.submissionId, reason.trim());
      opened();
      close();
    } catch (cause) {
      setError(cause.message || "Không thể mở phúc khảo.");
    } finally {
      setSaving(false);
    }
  };
  return (
    <Modal title="Mở phúc khảo" close={close}>
      <form className="form" onSubmit={submit}>
        <p>
          Bài {submission.pseudonym ?? submission.submissionId} sẽ được chuyển
          sang trạng thái cần xử lý.
        </p>
        <label className="feedback">
          Lý do phúc khảo
          <textarea
            value={reason}
            onChange={(event) => setReason(event.target.value)}
            placeholder="Nhập lý do cần xem xét lại bài thi"
            required
          />
        </label>
        {error && <p className="form-error">{error}</p>}
        <div className="actions">
          <Button type="button" className="secondary" onClick={close}>
            Hủy
          </Button>
          <Button type="submit" disabled={saving}>
            {saving ? "Đang mở…" : "Mở phúc khảo"}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
function OfficeExam({
  exam,
  back,
  finalize,
  exportResults,
  configure,
  revision,
  submissions,
  reviews,
  results,
  refresh,
}) {
  const [uploadedCandidates, setUploadedCandidates] = useState({});
  const [uploadingCandidateId, setUploadingCandidateId] = useState(null);
  const [retryingSubmissionId, setRetryingSubmissionId] = useState(null);
  const [candidates, setCandidates] = useState([]);
  const [bindings, setBindings] = useState([]);
  const [candidateError, setCandidateError] = useState("");
  const [candidatesLoading, setCandidatesLoading] = useState(true);
  const [remarkingSubmission, setRemarkingSubmission] = useState(null);
  const [replacingSubmission, setReplacingSubmission] = useState(null);
  useEffect(() => {
    const aborter = new AbortController();
    setCandidatesLoading(true);
    setCandidateError("");
    Promise.all([
      examApi.listCandidates(exam.examId, { signal: aborter.signal }),
      examApi.listSubmissionBindings(exam.examId, { signal: aborter.signal }),
    ])
      .then(([candidatePayload, bindingPayload]) => {
        setCandidates(
          Array.isArray(candidatePayload)
            ? candidatePayload
            : (candidatePayload.items ?? []),
        );
        setBindings(
          Array.isArray(bindingPayload)
            ? bindingPayload
            : (bindingPayload.items ?? []),
        );
      })
      .catch((cause) => {
        if (cause.name !== "AbortError") {
          setCandidates([]);
          setCandidateError(cause.message);
        }
      })
      .finally(() => {
        if (!aborter.signal.aborted) setCandidatesLoading(false);
      });
    return () => aborter.abort();
  }, [exam.examId, revision]);
  const statusText = {
    UPLOADING: "Đang tải lên",
    UPLOADED: "Đã tải lên · chờ kiểm tra",
    VALIDATING: "Đang kiểm tra PDF",
    ANONYMIZING: "Đang ẩn danh",
    READY_FOR_GRADING: "Sẵn sàng chấm",
    GRADING: "Đang chấm",
    REVIEW_REQUIRED: "Cần xử lý",
    FAILED: "Xử lý thất bại",
    COMPLETED: "Đã chấm",
    FINALIZED: "Đã chốt",
  };
  // Review API orders OPEN/ACTION_AUTHORIZED first. Keep that first entry so
  // an older RESOLVED review cannot hide the live workflow for the same paper.
  const reviewBySubmission = (reviews ?? []).reduce((bySubmission, review) => {
    if (!bySubmission.has(review.submissionId))
      bySubmission.set(review.submissionId, review);
    return bySubmission;
  }, new Map());
  const resultBySubmission = new Map(
    (results ?? []).map((result) => [result.submissionId, result]),
  );
  const rows = candidates.map((candidate) => {
    const binding = bindings.find(
      (item) => item.candidateId === candidate.candidateId,
    );
    const submission = binding
      ? submissions.find((item) => item.submissionId === binding.submissionId)
      : null;
    const review = submission
      ? reviewBySubmission.get(submission.submissionId)
      : null;
    const result = submission
      ? resultBySubmission.get(submission.submissionId)
      : null;
    // A resolved review is audit history, not a current problem with the paper.
    const activeReview = ["OPEN", "ACTION_AUTHORIZED"].includes(review?.status);
    const issue = activeReview
      ? `${review.reasonType}: ${review.reason}`
      : (submission?.failureCode ?? "—");
    const score =
      result?.finalScore === null || result?.finalScore === undefined
        ? "—"
        : Number(result.finalScore).toFixed(2);
    return [
      candidate.candidateNumber,
      candidate.fullName,
      candidate.className ?? "—",
      submission?.updatedAt
        ? new Date(submission.updatedAt).toLocaleString("vi-VN")
        : uploadedCandidates[candidate.candidateNumber]
          ? "Vừa tải lên"
          : "—",
      statusText[submission?.status] ??
        (uploadedCandidates[candidate.candidateNumber]
          ? "Đã nộp"
          : "Chưa upload bài"),
      issue,
      score,
    ];
  });
  return (
    <>
      <Header crumb="PHÒNG KHẢO THÍ / KỲ THI" title={exam.name}>
        <Button className="secondary" onClick={back}>
          ← Danh sách kỳ thi
        </Button>
        <Button onClick={finalize}>Chốt điểm</Button>
        <Button className="secondary" onClick={configure}>
          Thiết lập
        </Button>
      </Header>
      <main className="content">
        <div className="detail">
          <div>
            <p className="exam-id">{exam.id} · ĐANG DIỄN RA</p>
            <h2>{exam.subject}</h2>
          </div>
        </div>
        <Info exam={exam} />
        <section className="table-box">
          <div className="section-head">
            <div>
              <h2>Danh sách thí sinh</h2>
              <p>
                {candidatesLoading
                  ? "Đang tải danh sách thí sinh…"
                  : `${candidates.length} thí sinh · ${exam.submitted} bài đã nộp`}{" "}
                ·{" "}
                {!exam.templateId
                  ? "Hãy chọn mẫu giấy thi trong Thiết lập trước khi tải bài."
                  : "Chọn tệp PDF ở đúng dòng thí sinh"}
              </p>
            </div>
          </div>
          {candidateError && (
            <p className="form-error">
              Không thể tải danh sách thí sinh: {candidateError}
            </p>
          )}
          <Table
            headers={[
              "Số báo danh",
              "Thí sinh",
              "Lớp",
              "Thời điểm nộp",
              "Trạng thái xử lý",
              "Vấn đề",
              "Điểm",
              "",
            ]}
            rows={rows}
            statusAt={4}
            issueAt={5}
            action={(row) => {
              const candidate = candidates.find(
                (item) => item.candidateNumber === row[0],
              );
              const binding = candidate
                ? bindings.find(
                    (item) => item.candidateId === candidate.candidateId,
                  )
                : null;
              const submission = binding
                ? submissions.find(
                    (item) => item.submissionId === binding.submissionId,
                  )
                : null;
              const review = submission
                ? reviewBySubmission.get(submission.submissionId)
                : null;
              const isUploading =
                uploadingCandidateId &&
                uploadingCandidateId === candidate?.candidateId;
              // Once a paper exists, only a Council-authorized review may
              // expose an office-side processing action. In particular, do
              // not offer a generic retry while a review has not been decided.
              const isCouncilActionAuthorized =
                review?.status === "ACTION_AUTHORIZED";
              const canRetry = false;
              const canOpenRemark =
                submission &&
                ["COMPLETED", "FINALIZED"].includes(submission.status);
              const canReplaceFile =
                submission?.status === "REVIEW_REQUIRED" &&
                isCouncilActionAuthorized &&
                review?.authorizedAction === "REPLACE_FILE";
              const technicalRetry =
                submission?.status === "REVIEW_REQUIRED" &&
                isCouncilActionAuthorized &&
                ["FORCE_ANONYMIZE", "REPROCESS"].includes(
                  review.authorizedAction,
                );

              if (canRetry || canReplaceFile || technicalRetry)
                return (
                  <div className="actions">
                    {canReplaceFile && (
                      <Button
                        onClick={() =>
                          setReplacingSubmission({ submission, review })
                        }
                      >
                        Thay bản scan
                      </Button>
                    )}
                    {technicalRetry && (
                      <Button
                        onClick={async () => {
                          setRetryingSubmissionId(submission.submissionId);
                          try {
                            await examApi.retryReviewProcessing(
                              submission.submissionId,
                              {
                                reviewId: review.reviewId,
                                step:
                                  review.authorizedAction === "FORCE_ANONYMIZE"
                                    ? "VALIDATE"
                                    : "ANONYMIZE",
                                force:
                                  review.authorizedAction === "FORCE_ANONYMIZE",
                              },
                            );
                            setCandidateError("");
                            refresh();
                          } catch (cause) {
                            setCandidateError(
                              cause.message ||
                                "Không thể chạy lại xử lý đã được Hội đồng duyệt.",
                            );
                          } finally {
                            setRetryingSubmissionId(null);
                          }
                        }}
                        disabled={
                          retryingSubmissionId === submission.submissionId
                        }
                      >
                        {retryingSubmissionId === submission.submissionId
                          ? "Đang xử lý…"
                          : review.authorizedAction === "FORCE_ANONYMIZE"
                            ? "Xử lý ngoại lệ mẫu"
                            : "Ẩn danh lại"}
                      </Button>
                    )}
                    {canRetry && (
                      <Button
                        className={
                          canReplaceFile || technicalRetry ? "secondary" : ""
                        }
                        disabled={
                          retryingSubmissionId === submission.submissionId
                        }
                        onClick={async () => {
                          if (
                            submission.status === "VALIDATING" &&
                            !window.confirm(
                              "Chỉ dùng khi job đã treo. Hệ thống sẽ gửi lại job validate hiện có. Tiếp tục?",
                            )
                          )
                            return;
                          setRetryingSubmissionId(submission.submissionId);
                          try {
                            await examApi.retrySubmissionValidation(
                              submission.submissionId,
                              {
                                recoverStalled:
                                  submission.status === "VALIDATING",
                              },
                            );
                            setCandidateError("");
                            refresh();
                          } catch (cause) {
                            setCandidateError(
                              cause.message ||
                                "Không thể thử lại xử lý bài thi.",
                            );
                          } finally {
                            setRetryingSubmissionId(null);
                          }
                        }}
                      >
                        {retryingSubmissionId === submission.submissionId
                          ? "Đang thử lại…"
                          : submission.status === "VALIDATING"
                            ? "Khôi phục job"
                            : "Thử lại"}
                      </Button>
                    )}
                  </div>
                );
              if (canOpenRemark)
                return (
                  <Button
                    className="secondary"
                    onClick={() => setRemarkingSubmission(submission)}
                  >
                    Mở phúc khảo
                  </Button>
                );
              if (submission) return <span>—</span>;

              return (
                <label className="upload-btn">
                  ⇧{" "}
                  {isUploading
                    ? "Đang tải…"
                    : uploadedCandidates[row[2]]
                      ? "Đã tải"
                      : !exam.templateId
                        ? "Chọn mẫu trước"
                        : "Tải bài thi"}
                  <input
                    type="file"
                    accept=".pdf,application/pdf"
                    disabled={!candidate || isUploading || !exam.templateId}
                    onChange={async (event) => {
                      const file = event.target.files?.[0];
                      if (!file || !candidate) return;

                      setUploadingCandidateId(candidate.candidateId);
                      try {
                        await examApi.uploadSubmission(exam, candidate, file, {
                          templateId: exam.templateId,
                        });
                        setUploadedCandidates((current) => ({
                          ...current,
                          [row[2]]: true,
                        }));
                        setCandidateError("");
                        refresh();
                      } catch (cause) {
                        setCandidateError(
                          cause.message || "Không thể tải lên bài thi.",
                        );
                      } finally {
                        setUploadingCandidateId(null);
                        event.target.value = "";
                      }
                    }}
                  />
                </label>
              );
            }}
          />
        </section>
        <div className="actions bottom">
          <Button
            className="secondary"
            onClick={() => exportResults(exam.examId)}
          >
            ⇩ Xuất kết quả kỳ thi
          </Button>
          <Button onClick={finalize}>Chốt điểm</Button>
        </div>
      </main>
      {remarkingSubmission && (
        <RemarkModal
          submission={remarkingSubmission}
          close={() => setRemarkingSubmission(null)}
          opened={refresh}
        />
      )}
      {replacingSubmission && (
        <ReplaceScanModal
          submission={replacingSubmission.submission}
          review={replacingSubmission.review}
          close={() => setReplacingSubmission(null)}
          refresh={refresh}
        />
      )}
    </>
  );
}
function Finalize({ back, submissions = [], refresh }) {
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

export {
  SetupExam, CreateModal, OfficeHome, TemplateEditor, TemplateList, OfficeExam, Finalize,
  ExamCard, AssignmentModal, RegradeAssignmentModal, ReviewDecisionModal, ReviewNotes,
};

