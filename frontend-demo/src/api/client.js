const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080").replace(/\/$/, "");

export class ApiError extends Error {
  constructor(message, status, payload) {
    super(message);
    this.status = status;
    this.payload = payload;
  }
}

export const getStoredToken = () => sessionStorage.getItem("exam-grading.access-token") ?? undefined;

export async function request(path, { token = getStoredToken(), method = "GET", body, headers = {}, signal } = {}) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method,
    signal,
    headers: {
      Accept: "application/json",
      ...(body ? { "Content-Type": "application/json" } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers,
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const contentType = response.headers.get("content-type") ?? "";
  const payload = contentType.includes("application/json") ? await response.json() : null;
  if (!response.ok) throw new ApiError(payload?.message ?? payload?.detail ?? `Yêu cầu thất bại (${response.status})`, response.status, payload);
  return payload;
}

export async function upload(path, file, { token = getStoredToken(), signal } = {}) {
  const form = new FormData();
  form.append("file", file);
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: "POST",
    signal,
    headers: { Accept: "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: form,
  });
  const contentType = response.headers.get("content-type") ?? "";
  const payload = contentType.includes("application/json") ? await response.json() : null;
  if (!response.ok) throw new ApiError(payload?.message ?? payload?.detail ?? `Yêu cầu thất bại (${response.status})`, response.status, payload);
  return payload;
}

/**
 * Opens an authenticated SSE stream. Native EventSource cannot be used here
 * because the gateway requires a Bearer token on every request.
 */
export async function readEventStream(path, {
  token = getStoredToken(), lastEventId,
  signal, onEvent,
} = {}) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    signal,
    headers: {
      Accept: "text/event-stream",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(lastEventId ? { "Last-Event-ID": String(lastEventId) } : {}),
    },
  });
  if (!response.ok) throw new ApiError(`Không thể đồng bộ trạng thái bài thi (${response.status})`, response.status);
  if (!response.body) throw new Error("Máy chủ không trả về luồng trạng thái bài thi.");

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  let event = {};

  const dispatch = () => {
    if (event.data !== undefined && event.event === "submission-status") {
      onEvent?.({ id: event.id, ...JSON.parse(event.data) });
    }
    event = {};
  };
  const consumeLine = (line) => {
    if (!line) {
      dispatch();
      return;
    }
    if (line.startsWith(":")) return;
    const separator = line.indexOf(":");
    const field = separator === -1 ? line : line.slice(0, separator);
    const value = separator === -1 ? "" : line.slice(separator + 1).replace(/^ /, "");
    if (field === "id") event.id = value;
    if (field === "event") event.event = value;
    if (field === "data") event.data = event.data === undefined ? value : `${event.data}\n${value}`;
  };

  while (true) {
    const { done, value } = await reader.read();
    buffer += decoder.decode(value ?? new Uint8Array(), { stream: !done });
    let lineEnd;
    while ((lineEnd = buffer.indexOf("\n")) !== -1) {
      const line = buffer.slice(0, lineEnd).replace(/\r$/, "");
      buffer = buffer.slice(lineEnd + 1);
      consumeLine(line);
    }
    if (done) {
      if (buffer) consumeLine(buffer.replace(/\r$/, ""));
      dispatch();
      return;
    }
  }
}

export { API_BASE_URL };
