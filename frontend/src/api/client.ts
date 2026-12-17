import { API_BASE_URL } from "../config";

const ACCESS_KEY = "cms.accessToken";
const REFRESH_KEY = "cms.refreshToken";

export class ApiError extends Error {
  constructor(
    message: string,
    public readonly status: number,
    public readonly body: unknown = null,
  ) {
    super(message);
  }
}

export const tokenStore = {
  get access() {
    return localStorage.getItem(ACCESS_KEY);
  },
  get refresh() {
    return localStorage.getItem(REFRESH_KEY);
  },
  set(access: string, refresh?: string) {
    localStorage.setItem(ACCESS_KEY, access);
    if (refresh) localStorage.setItem(REFRESH_KEY, refresh);
  },
  clear() {
    localStorage.removeItem(ACCESS_KEY);
    localStorage.removeItem(REFRESH_KEY);
  },
};

let onUnauthorized: () => void = () => undefined;
export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler;
}

let refreshing: Promise<boolean> | null = null;

async function refreshAccessToken(): Promise<boolean> {
  const refreshToken = tokenStore.refresh;
  if (!refreshToken) return false;
  if (!refreshing) {
    refreshing = fetch(`${API_BASE_URL}/api/v1/auth/refresh`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken }),
    })
      .then(async (res) => {
        if (!res.ok) return false;
        const data = (await res.json()) as { accessToken: string };
        tokenStore.set(data.accessToken);
        return true;
      })
      .catch(() => false)
      .finally(() => {
        refreshing = null;
      });
  }
  return refreshing;
}

type Options = {
  method?: string;
  body?: unknown;
  query?: Record<string, string | number | boolean | null | undefined>;
  raw?: boolean;
};

function buildUrl(path: string, query?: Options["query"]) {
  const url = new URL(`${API_BASE_URL}${path}`);
  if (query) {
    Object.entries(query).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== "") url.searchParams.set(key, String(value));
    });
  }
  return url.toString();
}

async function send(path: string, options: Options, retry: boolean): Promise<Response> {
  const headers: Record<string, string> = { Accept: "application/json" };
  const token = tokenStore.access;
  if (token) headers.Authorization = `Bearer ${token}`;
  let body: BodyInit | undefined;
  if (options.body instanceof FormData) {
    body = options.body;
  } else if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
    body = JSON.stringify(options.body);
  }
  const res = await fetch(buildUrl(path, options.query), { method: options.method ?? "GET", headers, body });
  if (res.status === 401 && retry && (await refreshAccessToken())) {
    return send(path, options, false);
  }
  if (res.status === 401) {
    tokenStore.clear();
    onUnauthorized();
  }
  return res;
}

async function errorFrom(res: Response): Promise<ApiError> {
  let body: unknown = null;
  let message = `Lỗi ${res.status}`;
  try {
    body = await res.json();
    if (body && typeof body === "object" && "message" in body && typeof (body as { message: unknown }).message === "string") {
      message = (body as { message: string }).message;
    }
  } catch {
    /* không có nội dung JSON */
  }
  if (res.status === 403 && message === `Lỗi 403`) message = "Bạn không có quyền thực hiện thao tác này";
  if (res.status === 401 && message === `Lỗi 401`) message = "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại";
  return new ApiError(message, res.status, body);
}

export async function api<T>(path: string, options: Options = {}): Promise<T> {
  const res = await send(path, options, true);
  if (!res.ok) throw await errorFrom(res);
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}

/** Tải nhị phân (ảnh tem, file Excel) kèm token. */
export async function apiBlob(path: string): Promise<Blob> {
  const res = await send(path, { raw: true }, true);
  if (!res.ok) throw await errorFrom(res);
  return res.blob();
}

export async function login(username: string, password: string) {
  const res = await fetch(`${API_BASE_URL}/api/v1/auth/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username, password }),
  });
  if (!res.ok) {
    const error = await errorFrom(res);
    throw error.message.startsWith("Lỗi ") || error.message.startsWith("Phiên")
      ? new ApiError("Tên đăng nhập hoặc mật khẩu không đúng", res.status)
      : error;
  }
  const data = (await res.json()) as { accessToken: string; refreshToken: string };
  tokenStore.set(data.accessToken, data.refreshToken);
}
