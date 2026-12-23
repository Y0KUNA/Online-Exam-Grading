import { useEffect, useState } from "react";
import { authApi, examApi, gradingApi, reviewApi } from "../../api/index.js";
import Button from "../../components/Button";
import Modal from "../../components/Modal";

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
function VariantQuestions({ items }) {
  if (!items.length) return <p className="empty-state">Chưa có câu hỏi.</p>;
  return (
    <ol className="council-question-list">
      {items.map((item) => (
        <li key={item.questionId}>
          <div>
            <b>{item.itemCode}</b>
            <small>{Number(item.maxScore ?? 0).toFixed(2)} điểm</small>
          </div>
          {item.children?.length > 0 && (
            <VariantQuestions items={item.children} />
          )}
        </li>
      ))}
    </ol>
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
  const [variantFiles, setVariantFiles] = useState([]);
  const [variantPreview, setVariantPreview] = useState(null);
  const [importingVariants, setImportingVariants] = useState(false);
  const [variants, setVariants] = useState([]);
  const [selectedVariant, setSelectedVariant] = useState(null);
  const [loadingVariant, setLoadingVariant] = useState("");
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
  const loadVariants = async () => {
    const items = await examApi.listVariants(examId);
    setVariants(Array.isArray(items) ? items : []);
  };
  useEffect(() => {
    loadVariants().catch((cause) =>
      setError(cause.message || "Không thể tải các mã đề."),
    );
  }, [examId]);
  const showVariant = async (variantId) => {
    setLoadingVariant(variantId);
    setError("");
    try {
      setSelectedVariant(await examApi.variant(examId, variantId));
    } catch (cause) {
      setError(cause.message || "Không thể mở mã đề.");
    } finally {
      setLoadingVariant("");
    }
  };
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
  const previewVariants = async () => {
    const all = Array.from(variantFiles);
    const structure = all.find(
      (file) => file.name.toLowerCase() === "structure.xlsx",
    );
    if (!structure) {
      setError("Thư mục phải có structure.xlsx.");
      return;
    }
    setError("");
    try {
      setVariantPreview(
        await examApi.previewVariantFolder(
          examId,
          structure,
          all.filter((file) => file !== structure),
        ),
      );
    } catch (cause) {
      setError(cause.message || "Không thể kiểm tra mã đề.");
    }
  };
  const importVariants = async () => {
    const all = Array.from(variantFiles);
    const structure = all.find(
      (file) => file.name.toLowerCase() === "structure.xlsx",
    );
    if (!structure || !variantPreview?.valid) return;
    setImportingVariants(true);
    setError("");
    try {
      await examApi.importVariantFolder(
        examId,
        structure,
        all.filter((file) => file !== structure),
      );
      await loadVariants();
      setMessage(
        "Đã import các mã đề hợp lệ. Hướng dẫn chấm và cấu trúc bên dưới đã chuyển sang từng mã đề.",
      );
      setVariantPreview(null);
      refresh();
    } catch (cause) {
      setError(cause.message || "Không thể import mã đề.");
    } finally {
      setImportingVariants(false);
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
          <b>Import nhiều mã đề</b>
          <p>
            Chọn thư mục chứa <code>structure.xlsx</code> và các PDF theo mã đề.
            Hệ thống kiểm tra trước khi lưu.
          </p>
          <label className="upload">
            <b>Thư mục hướng dẫn chấm</b>
            <input
              type="file"
              webkitdirectory=""
              directory=""
              multiple
              onChange={(event) => {
                setVariantFiles(event.target.files);
                setVariantPreview(null);
                previewVariants();
              }}
            />
          </label>
          {/* <div className="actions">
            <Button
              type="button"
              onClick={previewVariants}
              disabled={!variantFiles.length}
            >
              Xem trước mã đề
            </Button>
          </div> */}
          {variantPreview && (
            <div className={variantPreview.valid ? "success" : "form-error"}>
              {variantPreview.errors?.map((item) => (
                <div key={item}>{item}</div>
              ))}
              {variantPreview.variants?.map((item) => (
                <div key={item.examVariant}>
                  Mã đề {item.examVariant}: {item.totalScore} điểm{" "}
                  {item.pdfPresent ? "✓ PDF" : "✗ thiếu PDF"}
                </div>
              ))}
              {variantPreview.valid && (
                <Button
                  type="button"
                  onClick={importVariants}
                  disabled={importingVariants}
                >
                  {importingVariants ? "Đang import…" : "Xác nhận import"}
                </Button>
              )}
            </div>
          )}
          {variants.length > 0 && (
            <>
              <section className="rubric-pdf-picker">
                <b>Chọn mã đề để xem hướng dẫn chấm và cấu trúc điểm</b>
                {variants
                  .filter((item) => !item.supersededAt)
                  .map((item) => (
                    <Button
                      key={item.variantId}
                      type="button"
                      className={
                        selectedVariant?.variantId === item.variantId
                          ? ""
                          : "secondary"
                      }
                      disabled={loadingVariant === item.variantId}
                      onClick={() =>
                        selectedVariant?.variantId === item.variantId
                          ? setSelectedVariant(null)
                          : showVariant(item.variantId)
                      }
                    >
                      {loadingVariant === item.variantId
                        ? "Đang mở…"
                        : `Mã đề ${item.variantCode} · ${Number(item.totalScore).toFixed(2)} điểm`}
                    </Button>
                  ))}
              </section>
              {selectedVariant && (
                <section className="rubric-variant-grid">
                  <section className="council-resource-card">
                    <h3>
                      Hướng dẫn chấm · Mã đề {selectedVariant.variantCode}
                    </h3>
                    {selectedVariant.rubricPdfAccessUrl ? (
                      <iframe
                        title={`Hướng dẫn chấm mã đề ${selectedVariant.variantCode}`}
                        src={selectedVariant.rubricPdfAccessUrl}
                      />
                    ) : (
                      <p className="empty-state">Không thể tải PDF.</p>
                    )}
                  </section>
                  <section className="council-resource-card">
                    <h3>
                      Cấu trúc câu hỏi ·{" "}
                      {Number(selectedVariant.totalScore).toFixed(2)} điểm
                    </h3>
                    <VariantQuestions items={selectedVariant.questions ?? []} />
                  </section>
                </section>
              )}
            </>
          )}
        </section>
        {/* <section>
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
        </section> */}
        {/* <RubricStructureEditor examId={examId} action={action} /> */}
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
function AssignmentModal({ exam, submissions, close, refresh }) {
  const [graders, setGraders] = useState([]);
  const [graderIds, setGraderIds] = useState([]);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const ready = submissions.filter(
    (item) => item.status === "READY_FOR_GRADING",
  );
  const gradersPerSubmission = exam.crossGradingEnabled
    ? Number(exam.graderCount ?? 2)
    : 1;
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
    if (graderIds.length < gradersPerSubmission) {
      setError(
        exam.crossGradingEnabled
          ? `Chấm chéo yêu cầu chọn ít nhất ${gradersPerSubmission} giám khảo.`
          : "Hãy chọn ít nhất một giám khảo.",
      );
      return;
    }
    setSaving(true);
    setError("");
    try {
      await gradingApi.assign(exam.examId, {
        submissionIds: ready.map((item) => item.submissionId),
        graderIds,
      });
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
        <p>
          Hệ thống sẽ tự phân công tất cả {ready.length} bài sẵn sàng chấm theo
          vòng tròn giữa các giám khảo được chọn.
          {exam.crossGradingEnabled &&
            ` Mỗi bài sẽ có ${gradersPerSubmission} giám khảo khác nhau.`}
        </p>
        <section>
          <b>Bài đủ điều kiện phân công ({ready.length})</b>
          {!ready.length ? (
            <p className="empty-state">
              Chưa có bài nào đạt trạng thái “Sẵn sàng chấm”.
            </p>
          ) : (
            <p className="empty-state">
              Tất cả bài đủ điều kiện sẽ được hệ thống tự chia đều.
            </p>
          )}
        </section>
        <section>
          <b>Giám khảo đã chọn ({graderIds.length})</b>
          <div className="choice-list">
            {graders.map((grader) => (
              <label key={grader.userId}>
                <input
                  type="checkbox"
                  checked={graderIds.includes(grader.userId)}
                  onChange={() => toggle(setGraderIds, grader.userId)}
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
function ReplaceScanModal({ submission, review, candidate, close, refresh }) {
  const [file, setFile] = useState(null);
  const [reason, setReason] = useState("");
  const [variants, setVariants] = useState([]);
  const [examVariant, setExamVariant] = useState(candidate?.examVariant ?? "");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  useEffect(() => {
    const aborter = new AbortController();
    examApi
      .listVariants(submission.examId, { signal: aborter.signal })
      .then((items) => setVariants(items.filter((item) => !item.supersededAt)))
      .catch(() => setVariants([]));
    return () => aborter.abort();
  }, [submission.examId]);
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
      if (candidate && examVariant !== (candidate.examVariant ?? "")) {
        await examApi.updateCandidate(
          submission.examId,
          candidate.candidateId,
          {
            examVariant: examVariant || null,
          },
        );
      }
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
        {variants.length > 0 && candidate && (
          <label className="feedback">
            Mã đề của bản scan thay thế
            <select
              value={examVariant}
              onChange={(event) => setExamVariant(event.target.value)}
            >
              <option value="">Chưa xác định</option>
              {variants.map((variant) => (
                <option key={variant.variantId} value={variant.variantCode}>
                  {variant.variantCode}
                </option>
              ))}
            </select>
            <small>
              Nếu khác mã đề cũ, hệ thống sẽ cập nhật roster rồi lấy mã đề mới
              khi hoàn tất thay bản scan.
            </small>
          </label>
        )}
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

export {
  SetupExam,
  CreateModal,
  ExamCard,
  AssignmentModal,
  RegradeAssignmentModal,
  ReplaceScanModal,
  ReviewNotes,
  ReviewDecisionModal,
  RemarkModal,
};
