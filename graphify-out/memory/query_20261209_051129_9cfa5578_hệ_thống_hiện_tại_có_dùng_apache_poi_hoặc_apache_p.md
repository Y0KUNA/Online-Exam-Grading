---
type: "query"
date: "2026-12-09T05:11:29.472484+00:00"
question: "hệ thống hiện tại có dùng apache poi hoặc apache pdf để xử lý file không"
contributor: "graphify"
outcome: "useful"
source_nodes: ["DocxRubricParser", "ExportService", "PageMasker", "ValidationWorker"]
---

# Q: hệ thống hiện tại có dùng apache poi hoặc apache pdf để xử lý file không

## Answer

Expanded from original query via vocab: [apache, poi, pdf, pdfbox, docx, xlsx, export, render]. Có. Apache POI 5.4.1 được dùng ở exam-grading-service để parse rubric DOCX qua XWPF và ở result-review-service để xuất XLSX streaming qua SXSSFWorkbook. Apache PDFBox 2.0.31 được dùng ở submission-service để kiểm tra PDF, tạo preview/render trang và ẩn danh hóa bằng cách render/mask các vùng trên PDF. Apache PDF không phải tên artifact; thư viện thực tế là Apache PDFBox.

## Outcome

- Signal: useful

## Source Nodes

- DocxRubricParser
- ExportService
- PageMasker
- ValidationWorker