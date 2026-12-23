import { API_BASE_URL, ApiError, getStoredToken, request, upload } from "./client";

export const DEFAULT_PAPER_TEMPLATE_ID = "0a809b8a-4b10-4b64-9305-000000000001";

export const examApi = {
  listExams: (options) => request("/api/v1/exams", options),
  listQuestions: (examId, options) => request(`/api/v1/exams/${examId}/questions`, options),
  createExam: (exam, options) => request("/api/v1/exams", { ...options, method: "POST", body: exam }),
  setTemplate: (examId, templateId, options) => request(`/api/v1/exams/${examId}/template`, { ...options, method: "PUT", body: { templateId } }),
  addQuestion: (examId, question, options) => request(`/api/v1/exams/${examId}/questions`, { ...options, method: "POST", body: question }),
  replaceQuestionTree: (examId, items, options) => request(`/api/v1/exams/${examId}/questions/tree`, { ...options, method: "PUT", body: { items } }),
  createRubric: (examId, content, options) => request(`/api/v1/exams/${examId}/rubrics`, { ...options, method: "POST", body: { content } }),
  listRubrics: (examId, options) => request(`/api/v1/exams/${examId}/rubrics`, options),
  listVariants: (examId, options) => request(`/api/v1/exams/${examId}/variants`, options),
  variant: (examId, variantId, options) => request(`/api/v1/exams/${examId}/variants/${variantId}`, options),
  previewVariantFolder: (examId, structure, pdfs, { token, signal } = {}) => {
    const body = new FormData(); body.append("structure", structure, "structure.xlsx");
    pdfs.forEach((file) => body.append("pdfs", file, file.name));
    return fetch(`${API_BASE_URL}/api/v1/exams/${examId}/variants/import/preview`, { method: "POST", signal, headers: token || getStoredToken() ? { Authorization: `Bearer ${token ?? getStoredToken()}` } : {}, body }).then(async (response) => { const value = await response.json(); if (!response.ok) throw new ApiError(value.message ?? "Không thể kiểm tra thư mục", response.status, value); return value; });
  },
  importVariantFolder: (examId, structure, pdfs, { token, signal } = {}) => {
    const body = new FormData(); body.append("structure", structure, "structure.xlsx");
    pdfs.forEach((file) => body.append("pdfs", file, file.name));
    return fetch(`${API_BASE_URL}/api/v1/exams/${examId}/variants/import`, { method: "POST", signal, headers: token || getStoredToken() ? { Authorization: `Bearer ${token ?? getStoredToken()}` } : {}, body }).then(async (response) => { const value = await response.json(); if (!response.ok) throw new ApiError(value.message ?? "Không thể import mã đề", response.status, value); return value; });
  },
  rubricPdf: (examId, rubricId, options) => request(`/api/v1/exams/${examId}/rubrics/${rubricId}/file`, options),
  uploadRubricPdf: async (examId, file, { token, signal } = {}) => {
    const started = await request(`/api/v1/exams/${examId}/rubrics/upload`, {
      token, signal, method: "POST",
      body: { fileName: file.name, fileSizeBytes: file.size, contentType: file.type || "application/pdf" },
    });
    const form = new FormData();
    for (const [name, value] of Object.entries(started.upload?.fields ?? {})) form.append(name, String(value));
    form.append("file", file, file.name);
    const response = await fetch(started.upload?.url, { method: "POST", signal, body: form });
    if (!response.ok) throw new ApiError(`Không thể tải rubric PDF lên storage (${response.status})`, response.status);
    return request(`/api/v1/exams/${examId}/rubrics/${started.rubricId}/complete`, { token, signal, method: "POST", body: {} });
  },
  activateRubric: (examId, rubricId, options) => request(`/api/v1/exams/${examId}/rubrics/${rubricId}/activate`, { ...options, method: "POST", body: { confirmed: true } }),
  activateExam: (examId, options) => request(`/api/v1/exams/${examId}/activate`, { ...options, method: "POST" }),
  closeExam: (examId, options) => request(`/api/v1/exams/${examId}/close`, { ...options, method: "POST" }),
  importRoster: (examId, file, options) => upload(`/api/v1/exams/${examId}/candidates/import`, file, options),
  uploadSubmission: async (exam, candidate, file, { templateId, token, signal } = {}) => {
    const examId = exam.examId;
    const initResponse = await request(`/api/v1/exams/${examId}/submissions`, {
      token,
      signal,
      method: "POST",
      body: {
        candidateId: candidate.candidateId,
        templateId: templateId ?? DEFAULT_PAPER_TEMPLATE_ID,
        fileName: file.name,
        fileSizeBytes: file.size,
        contentType: file.type || "application/pdf",
        examName: exam.name,
        examTime: exam.examTime ?? exam.time,
        subject: exam.subject,
        candidateName: candidate.fullName,
        // Candidate roster is the source of truth for the paper code. Carry it
        // into Submission at init so assignment/grading can select its rubric.
        examVariant: candidate.examVariant ?? null,
      },
    });

    if (!initResponse?.submissionId) return initResponse;

    const uploadConfig = initResponse.upload ?? {};
    const uploadUrl = uploadConfig.url ?? uploadConfig.uploadUrl ?? null;
    if (uploadUrl) {
      const form = new FormData();
      for (const [name, value] of Object.entries(uploadConfig.fields ?? {})) {
        form.append(name, String(value));
      }
      form.append("file", file, file.name);

      const rawUpload = await fetch(uploadUrl, {
        method: "POST",
        signal,
        body: form,
      });

      if (!rawUpload.ok) {
        const rawText = await rawUpload.text().catch(() => "");
        throw new ApiError(`Không thể tải bài thi lên storage (${rawUpload.status})`, rawUpload.status, rawText ? { message: rawText } : null);
      }
    }

    return request(`/api/v1/submissions/${initResponse.submissionId}/complete`, {
      token,
      signal,
      method: "POST",
      body: {},
    });
  },
  retrySubmissionValidation: (submissionId, { forceTemplateSize = false, recoverStalled = false, ...options } = {}) => request(
    `/api/v1/submissions/${submissionId}/admin/retry-validation`,
    { ...options, method: "POST", body: { forceTemplateSize, recoverStalled } },
  ),
  retryReviewProcessing: (submissionId, { step, reviewId, force = false, templateId, ...options }) => request(
    `/api/v1/submissions/${submissionId}/retry`,
    { ...options, method: "POST", body: { step, reviewId, force, ...(templateId ? { templateId } : {}) } },
  ),
  replaceSubmissionFile: async (submissionId, file, reason, { token, signal } = {}) => {
    const started = await request(`/api/v1/submissions/${submissionId}/replace-file`, {
      token,
      signal,
      method: "POST",
      body: {
        reason,
        fileName: file.name,
        fileSizeBytes: file.size,
        contentType: file.type || "application/pdf",
      },
    });
    const replacement = started.replacement ?? started;
    const uploadConfig = replacement.upload ?? {};
    if (!replacement.replacementId || !uploadConfig.url) {
      throw new ApiError("Máy chủ không trả về thông tin tải bản scan thay thế.");
    }
    const form = new FormData();
    for (const [name, value] of Object.entries(uploadConfig.fields ?? {})) form.append(name, String(value));
    form.append("file", file, file.name);
    const rawUpload = await fetch(uploadConfig.url, { method: "POST", signal, body: form });
    if (!rawUpload.ok) {
      const rawText = await rawUpload.text().catch(() => "");
      throw new ApiError(`Không thể tải bản scan thay thế lên storage (${rawUpload.status})`, rawUpload.status,
        rawText ? { message: rawText } : null);
    }
    return request(`/api/v1/submissions/${submissionId}/replace-file/${replacement.replacementId}/complete`, {
      token,
      signal,
      method: "POST",
      body: {},
    });
  },
  listCandidates: (examId, options) => request(`/api/v1/exams/${examId}/candidates`, options),
  updateCandidate: (examId, candidateId, values, options) => request(
    `/api/v1/exams/${examId}/candidates/${candidateId}`,
    { ...options, method: "PATCH", body: values },
  ),
  listSubmissionBindings: (examId, options) => request(`/api/v1/exams/${examId}/submission-bindings`, options),
  listResults: (examId, options) => request(`/api/v1/exams/${examId}/results`, options),
  exportResults: async (examId, { token = getStoredToken(), signal } = {}) => {
    const response = await fetch(`${API_BASE_URL}/api/v1/exams/${examId}/results/export?format=xlsx`, {
      signal,
      headers: { Accept: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    });
    if (!response.ok) throw new ApiError("Không thể xuất kết quả", response.status);
    return response.blob();
  },
};
