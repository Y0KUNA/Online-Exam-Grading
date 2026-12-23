import { useEffect, useMemo, useRef, useState } from "react";
import { authApi, examApi, gradingApi, paperTemplateApi, reviewApi } from "../../../api/index.js";
import { readEventStream } from "../../../api/client.js";
import { mapExams } from "../../../utils/examFormat";

const TOKEN_KEY = "exam-grading.access-token";

const toWorkspaceRole = (apiRole) => ({
  GRADER: "grader",
  COUNCIL: "council",
  EXAM_OFFICE: "office",
}[apiRole] ?? null);

const exportFileName = (exam) => {
  const safeName = Array.from(String(exam?.name ?? "ky-thi"))
    .filter((character) => character.charCodeAt(0) >= 32)
    .join("")
    .replace(/[<>:"/\\|?*]/g, " ")
    .replace(/\s+/g, " ")
    .trim() || "ky-thi";
  const date = new Date(exam?.examTime);
  if (Number.isNaN(date.getTime())) return `ket-qua-${safeName}.xlsx`;
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Ho_Chi_Minh",
    year: "numeric", month: "2-digit", day: "2-digit",
    hour: "2-digit", minute: "2-digit", hourCycle: "h23",
  }).formatToParts(date).reduce((values, part) => ({ ...values, [part.type]: part.value }), {});
  return `ket-qua-${safeName}-${parts.year}-${parts.month}-${parts.day}_${parts.hour}-${parts.minute}.xlsx`;
};

const getTokenRole = (token) => JSON.parse(
  atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")),
).role;

const toItems = (payload) => Array.isArray(payload) ? payload : payload?.items ?? payload?.content ?? [];

// FINALIZED is the terminal state after a completed paper is locked. It must
// remain part of the "đã chấm" total shown on exam cards.
const hasCompletedGrading = (submission) =>
  ["COMPLETED", "FINALIZED"].includes(submission.status);

const listAllSubmissions = async (examId, options = {}) => {
  const items = [];
  let cursor;
  do {
    const payload = await gradingApi.listSubmissions(examId, {
      ...options,
      ...(cursor ? { cursor } : {}),
    });
    items.push(...toItems(payload));
    cursor = Array.isArray(payload) ? null : payload?.nextCursor;
  } while (cursor);
  // A submission may be refreshed while cursor pages are loading. Render one
  // current row per aggregate, never duplicate a file replacement/version.
  return [...new Map(items.map((item) => [item.submissionId, item])).values()];
};

// The grading endpoint returns only anonymized assignment data. Keep the shape used
// by the existing paper list, without falling back to the office-only submission API.
const toAssignedPapers = (items) => items.map((item) => ({
  ...item,
  submissionId: item.submissionId,
  pseudonym: item.pseudonym ?? item.submissionId,
  totalScore: item.totalScore,
}));

const withCouncilScores = (submissions, overview) => {
  const scoreBySubmission = new Map(toItems(overview).map((item) => [item.submissionId, item]));
  return submissions.map((submission) => ({ ...submission, ...(scoreBySubmission.get(submission.submissionId) ?? {}) }));
};

export default function useExamWorkspace() {
  const [authToken, setAuthToken] = useState(() => sessionStorage.getItem(TOKEN_KEY));
  const [role, setRole] = useState(() => {
    try { return toWorkspaceRole(getTokenRole(sessionStorage.getItem(TOKEN_KEY))); }
    catch { return null; }
  });
  const [authReady, setAuthReady] = useState(false);
  const [page, setPage] = useState("home");
  const [creating, setCreating] = useState(false);
  const [configuring, setConfiguring] = useState(false);
  const [selectedExamId, setSelectedExamId] = useState(null);
  const [examItems, setExamItems] = useState([]);
  const [submissions, setSubmissions] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [results, setResults] = useState([]);
  const [apiError, setApiError] = useState("");
  const [loading, setLoading] = useState(true);
  const [revision, setRevision] = useState(0);
  const [user, setUser] = useState(null);
  const [templates, setTemplates] = useState([]);
  const submissionEventId = useRef(new Map());

  const exams = useMemo(() => mapExams(examItems), [examItems]);
  const selectedExam = exams.find((item) => item.examId === selectedExamId) ?? exams[0];

  useEffect(() => {
    if (!authToken) { setAuthReady(true); return undefined; }
    const aborter = new AbortController();
    authApi.me({ token: authToken, signal: aborter.signal })
      .then((account) => { setUser(account); setAuthReady(true); })
      .catch((cause) => {
        if (cause.name === "AbortError") return;
        sessionStorage.removeItem(TOKEN_KEY);
        setAuthToken(null);
        setRole(null);
        setUser(null);
        setAuthReady(true);
      });
    return () => aborter.abort();
  }, [authToken]);

  useEffect(() => {
    if (!authToken || !authReady) { setLoading(false); return undefined; }
    if (role === "grader" && !user?.userId) return undefined;
    const aborter = new AbortController();
    const load = async () => {
      const payload = await examApi.listExams({ signal: aborter.signal });
      const examList = toItems(payload);
      if (role === "grader") {
        const assignedPapers = toAssignedPapers(toItems(await gradingApi.listAssignments(user.userId, { signal: aborter.signal })));
        const enriched = examList.map((exam) => {
          const papers = assignedPapers.filter((paper) => paper.examId === exam.examId);
          return {
            ...exam,
            submittedCount: papers.length,
            // A grader completes an assignment, while the submission itself can
            // remain GRADING until every assigned grader has finished.
            gradedCount: papers.filter((paper) => paper.assignmentStatus === "COMPLETED").length,
            reviewCount: 0,
          };
        }).filter((exam) => exam.submittedCount > 0);
        setExamItems(enriched);
        setSelectedExamId((current) => current ?? enriched[0]?.examId ?? null);
        setApiError("");
        return;
      }
      if (role === "council") {
        const enriched = await Promise.all(examList.map(async (exam) => {
          const [reviewPayload, submissionItems] = await Promise.all([
            reviewApi.listReviews(exam.examId, { signal: aborter.signal }),
            listAllSubmissions(exam.examId, { signal: aborter.signal }),
          ]);
          const reviewItems = toItems(reviewPayload);
          return {
            ...exam,
            submittedCount: submissionItems.length,
            gradedCount: submissionItems.filter(hasCompletedGrading).length,
            reviewCount: reviewItems.filter((item) => item.status !== "RESOLVED").length,
          };
        }));
        setExamItems(enriched);
        setSelectedExamId((current) => current ?? enriched[0]?.examId ?? null);
        setApiError("");
        return;
      }
      const enriched = await Promise.all(examList.map(async (exam) => {
        const calls = [listAllSubmissions(exam.examId, { signal: aborter.signal }), reviewApi.listReviews(exam.examId)];
        if (role === "office") calls.unshift(examApi.listCandidates(exam.examId));
        const results = await Promise.all(calls);
        const candidates = role === "office" ? toItems(results[0]) : null;
        const submissionItems = toItems(results[role === "office" ? 1 : 0]);
        const reviewItems = toItems(results[role === "office" ? 2 : 1]);
        return {
          ...exam,
          candidateCount: candidates?.length ?? exam.candidateCount ?? 0,
          submittedCount: submissionItems.length,
          gradedCount: submissionItems.filter(hasCompletedGrading).length,
          reviewCount: reviewItems.filter((item) => item.status !== "RESOLVED").length,
        };
      }));
      setExamItems(enriched);
      setSelectedExamId((current) => current ?? enriched[0]?.examId ?? null);
      setApiError("");
    };
    load()
      .catch((cause) => {
        if (cause.name !== "AbortError") {
          setExamItems([]);
          setApiError("Không thể tải dữ liệu từ máy chủ.");
        }
      })
      .finally(() => { if (!aborter.signal.aborted) setLoading(false); });
    return () => aborter.abort();
  }, [authToken, role, authReady, user?.userId, revision]);

  useEffect(() => {
    if (!authToken || role !== "office") { setTemplates([]); return undefined; }
    const aborter = new AbortController();
    paperTemplateApi.list({ signal: aborter.signal })
      .then((payload) => setTemplates(toItems(payload)))
      .catch((cause) => { if (cause.name !== "AbortError") setApiError("Không thể tải danh sách mẫu giấy thi."); });
    return () => aborter.abort();
  }, [authToken, role, revision]);

  useEffect(() => {
    if (!selectedExamId || (role === "grader" && !user?.userId)) return undefined;
    const aborter = new AbortController();
    if (role === "grader") {
      gradingApi.listAssignments(user.userId, { signal: aborter.signal })
        .then((payload) => {
          const assignedPapers = toAssignedPapers(toItems(payload));
          setSubmissions(assignedPapers.filter((paper) => paper.examId === selectedExamId));
          setReviews([]); setResults([]);
        })
        .catch((cause) => {
          if (cause.name !== "AbortError") setApiError("Không thể tải danh sách bài được phân công.");
        });
      return () => aborter.abort();
    }
    if (role === "council") {
      Promise.all([
        listAllSubmissions(selectedExamId, { signal: aborter.signal }),
        gradingApi.councilOverview(selectedExamId, { signal: aborter.signal }),
        reviewApi.listReviews(selectedExamId, { signal: aborter.signal }),
      ])
        .then(([submissionItems, overview, reviewPayload]) => {
          setSubmissions(withCouncilScores(submissionItems, overview));
          setReviews(toItems(reviewPayload)); setResults([]);
        })
        .catch((cause) => {
          if (cause.name !== "AbortError") setApiError("Không thể tải danh sách review.");
        });
      return () => aborter.abort();
    }
    Promise.all([
      listAllSubmissions(selectedExamId, { signal: aborter.signal }),
      reviewApi.listReviews(selectedExamId, { signal: aborter.signal }),
      examApi.listResults(selectedExamId, { signal: aborter.signal }),
    ])
      .then(([nextSubmissions, nextReviews, nextResults]) => {
        setSubmissions(toItems(nextSubmissions));
        setReviews(toItems(nextReviews));
        setResults(toItems(nextResults));
      })
      .catch((cause) => {
        if (cause.name !== "AbortError") setApiError("Một số dữ liệu chi tiết chưa tải được từ API.");
      });
    return () => aborter.abort();
  }, [selectedExamId, revision, role, user?.userId]);

  // Keep every role's projection current while workers and grading workflows change a submission.
  // The REST reload is intentional: it prevents an old replayed SSE event from
  // overwriting the current submission projection in local state.
  useEffect(() => {
    if (!authToken || !["office", "council", "grader"].includes(role) || !selectedExamId) return undefined;
    const aborter = new AbortController();
    let reconnectTimer;
    let refreshTimer;
    let fallbackTimer;
    let lastEventId = submissionEventId.current.get(selectedExamId);

    const scheduleRefresh = () => {
      clearTimeout(refreshTimer);
      refreshTimer = setTimeout(() => setRevision((value) => value + 1), 250);
    };
    const connect = async () => {
      try {
        await readEventStream(`/api/v1/exams/${selectedExamId}/submissions/events`, {
          token: authToken,
          lastEventId,
          signal: aborter.signal,
          onEvent: (event) => {
            if (event.id) {
              lastEventId = event.id;
              submissionEventId.current.set(selectedExamId, event.id);
            }
            // Update the row first, then reload the authoritative role-specific
            // projection. A paper reported for review becomes unavailable at once.
            setSubmissions((items) => items.map((item) =>
              item.submissionId === event.submissionId
                ? { ...item, status: event.status }
                : item,
            ));
            scheduleRefresh();
          },
        });
        if (!aborter.signal.aborted) reconnectTimer = setTimeout(connect, 1000);
      } catch {
        if (!aborter.signal.aborted) reconnectTimer = setTimeout(connect, 3000);
      }
    };
    // SSE only carries changes made after the connection is established. Reload
    // the REST projection once so statuses changed before subscribing are shown.
    scheduleRefresh();
    // Submission status is also read through the assignment REST projection.
    // This covers a server restart or a dropped stream that has no event to replay.
    if (role === "grader") {
      fallbackTimer = setInterval(() => setRevision((value) => value + 1), 15_000);
    }
    connect();
    return () => {
      aborter.abort();
      clearTimeout(reconnectTimer);
      clearTimeout(refreshTimer);
      clearInterval(fallbackTimer);
    };
  }, [authToken, role, selectedExamId]);

  const login = async (credentials) => {
    const response = await authApi.login(credentials);
    const workspace = toWorkspaceRole(getTokenRole(response.accessToken));
    if (!workspace) throw new Error("Tài khoản không có vai trò hợp lệ trong hệ thống.");
    sessionStorage.setItem(TOKEN_KEY, response.accessToken);
    setAuthToken(response.accessToken);
    setRole(workspace);
    setAuthReady(true);
    try { setUser(await authApi.me({ token: response.accessToken })); }
    catch { setUser(null); }
  };

  const logout = () => {
    sessionStorage.removeItem(TOKEN_KEY);
    setAuthToken(null);
    setUser(null);
    setPage("home");
  };

  const createExam = async (form, rosterFile) => {
    const created = await examApi.createExam(form);
    setExamItems((items) => [created, ...items]);
    setSelectedExamId(created.examId);
    setRevision((value) => value + 1);
    return rosterFile ? examApi.importRoster(created.examId, rosterFile) : null;
  };

  const exportResults = async (exam) => {
    try {
      const file = await examApi.exportResults(exam.examId);
      const url = URL.createObjectURL(file);
      const link = document.createElement("a");
      link.href = url;
      link.download = exportFileName(exam);
      link.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 0);
    } catch (cause) { setApiError(cause.message); }
  };

  const createTemplate = async (metadata, file) => {
    const created = await paperTemplateApi.create(metadata, file);
    setTemplates((items) => [created, ...items]);
    return created;
  };
  const deleteTemplate = async (templateId) => {
    await paperTemplateApi.remove(templateId);
    setTemplates((items) => items.filter((item) => item.templateId !== templateId));
  };

  return {
    authToken, authReady, role, page, creating, configuring, selectedExamId, exams, selectedExam,
    submissions, reviews, results, templates, apiError, loading, revision, user,
    login, logout, createExam, exportResults, createTemplate, deleteTemplate,
    registerGrader: authApi.registerGrader,
    openExam: (examId, destination = "exam") => {
      // Do not render the previous exam's async projection under the newly
      // selected exam header while its request is still in flight.
      setSubmissions([]); setReviews([]); setResults([]);
      // Opening the same exam again keeps selectedExamId unchanged. Advance
      // the revision so the detail-loading effect refetches its API data.
      setSelectedExamId(examId); setRevision((value) => value + 1); setPage(destination);
    },
    setPage, setCreating, setConfiguring,
    refreshExam: () => setRevision((value) => value + 1),
  };
}
