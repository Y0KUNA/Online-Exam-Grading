import { useEffect, useRef, useState } from "react";
import * as pdfjsLib from "pdfjs-dist";
import pdfWorker from "pdfjs-dist/build/pdf.worker.min.mjs?url";
import Button from "../../components/Button";
import Modal from "../../components/Modal";

pdfjsLib.GlobalWorkerOptions.workerSrc = pdfWorker;

export default function TemplateEditor({ close, onCreated }) {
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


