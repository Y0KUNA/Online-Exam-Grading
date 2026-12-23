import { useState } from "react";
import Button from "../../components/Button";
import Table from "../../components/Table";
import Header from "../../components/workspace/Header";

export default function TemplateList({ templates, create, remove }) {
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


