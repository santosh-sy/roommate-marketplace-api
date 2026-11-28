export type CribbyUser = {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  phoneNumber?: string | null;
  universityName?: string | null;
  userType: "STUDENT" | "ALUMNI" | "INCOMING_STUDENT" | "OTHER";
  accountType?: "TENANT" | "LANDLORD";
  role?: "USER" | "ADMIN";
  profilePhotoUrl?: string | null;
  bio?: string | null;
  gender?: string | null;
  verificationBadges: Array<
    "EMAIL_VERIFIED" | "STUDENT_VERIFIED" | "ALUMNI_VERIFIED" | "PHONE_VERIFIED" | "ID_VERIFIED"
  >;
};

export type AuthResponse = {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  accessTokenExpiresIn: number;
  user: CribbyUser;
};

export type RegisterPayload = {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  universityName?: string;
  userType: CribbyUser["userType"];
  accountType?: "TENANT" | "LANDLORD";
};

export type SessionRestoreResult =
  | { status: "authenticated"; auth: AuthResponse }
  | { status: "anonymous" }
  | { status: "recoverable-error"; message: string };

export class ApiError extends Error {
  constructor(message: string, public readonly status: number) {
    super(message);
    this.name = "ApiError";
  }
}

export class NetworkError extends Error {
  constructor(message = "Cribby cannot reach the API right now. Check the backend and try again.") {
    super(message);
    this.name = "NetworkError";
  }
}

const API_BASE_URL = (process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080").replace(/\/$/, "");
const SESSION_KEY = "cribby.auth";
const DEFAULT_REQUEST_TIMEOUT_MS = 10_000;

type RefreshOperation = { epoch: number; promise: Promise<AuthResponse> };

let sessionEpoch = 0;
let refreshOperation: RefreshOperation | null = null;

function readSession(): AuthResponse | null {
  const raw = sessionStorage.getItem(SESSION_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as AuthResponse;
  } catch {
    sessionStorage.removeItem(SESSION_KEY);
    return null;
  }
}

function saveSession(auth: AuthResponse) {
  sessionStorage.setItem(SESSION_KEY, JSON.stringify(auth));
}

function establishSession(auth: AuthResponse) {
  sessionEpoch += 1;
  saveSession(auth);
}

function invalidateSession() {
  sessionEpoch += 1;
  sessionStorage.removeItem(SESSION_KEY);
}

async function fetchResponse(path: string, options: RequestInit): Promise<Response> {
  const controller = new AbortController();
  let timedOut = false;
  const abortFromCaller = () => controller.abort(options.signal?.reason);
  if (options.signal?.aborted) abortFromCaller();
  else options.signal?.addEventListener("abort", abortFromCaller, { once: true });
  const timeout = window.setTimeout(() => {
    timedOut = true;
    controller.abort();
  }, DEFAULT_REQUEST_TIMEOUT_MS);
  try {
    return await fetch(`${API_BASE_URL}${path}`, { ...options, signal: controller.signal });
  } catch (error) {
    if (error instanceof NetworkError) throw error;
    if (timedOut) throw new NetworkError("The API took too long to respond. Please try again.");
    throw new NetworkError();
  } finally {
    window.clearTimeout(timeout);
    options.signal?.removeEventListener("abort", abortFromCaller);
  }
}

async function errorFromResponse(response: Response) {
  const body = await response.json().catch(() => null) as { message?: string } | null;
  return new ApiError(body?.message ?? `Request failed with status ${response.status}`, response.status);
}

async function parseResponse<T>(response: Response): Promise<T> {
  if (!response.ok) throw await errorFromResponse(response);
  return response.status === 204 ? undefined as T : response.json() as Promise<T>;
}

function jsonHeaders(headers?: HeadersInit, body?: BodyInit | null) {
  // Multipart bodies need the browser to set the Content-Type (with its boundary).
  if (typeof FormData !== "undefined" && body instanceof FormData) return { Accept: "application/json", ...headers };
  return { Accept: "application/json", "Content-Type": "application/json", ...headers };
}

export async function publicRequest<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetchResponse(path, { ...options, headers: jsonHeaders(options.headers) });
  return parseResponse<T>(response);
}

function beginRefresh(session: AuthResponse, epoch: number): RefreshOperation {
  if (refreshOperation?.epoch === epoch) return refreshOperation;
  const operation: RefreshOperation = {
    epoch,
    promise: publicRequest<AuthResponse>("/api/auth/refresh", {
      method: "POST",
      body: JSON.stringify({ refreshToken: session.refreshToken }),
    }),
  };
  refreshOperation = operation;
  void operation.promise.finally(() => {
    if (refreshOperation === operation) refreshOperation = null;
  }).catch(() => undefined);
  return operation;
}

async function refreshSession(session: AuthResponse, epoch: number): Promise<AuthResponse> {
  try {
    const refreshed = await beginRefresh(session, epoch).promise;
    if (sessionEpoch !== epoch || !readSession()) {
      throw new ApiError("Your session has ended. Please sign in again.", 401);
    }
    saveSession(refreshed);
    return refreshed;
  } catch (error) {
    if (error instanceof ApiError && error.status >= 400 && error.status < 500 && sessionEpoch === epoch) {
      invalidateSession();
    }
    throw error;
  }
}

export async function authenticatedRequest<T>(path: string, options: RequestInit = {}): Promise<T> {
  const session = readSession();
  if (!session) throw new ApiError("Your session has expired. Please sign in again.", 401);
  const epoch = sessionEpoch;
  const send = (accessToken: string) => fetchResponse(path, {
    ...options,
    headers: jsonHeaders({ ...options.headers, Authorization: `Bearer ${accessToken}` }, options.body),
  });

  let response = await send(session.accessToken);
  if (response.status !== 401) {
    if (sessionEpoch !== epoch) throw new ApiError("Your session has ended. Please sign in again.", 401);
    const result = await parseResponse<T>(response);
    if (sessionEpoch !== epoch) throw new ApiError("Your session has ended. Please sign in again.", 401);
    return result;
  }

  const refreshed = await refreshSession(session, epoch);
  if (sessionEpoch !== epoch) throw new ApiError("Your session has ended. Please sign in again.", 401);
  response = await send(refreshed.accessToken);
  if (response.status === 401) {
    if (sessionEpoch === epoch) invalidateSession();
    throw await errorFromResponse(response);
  }
  const result = await parseResponse<T>(response);
  if (sessionEpoch !== epoch) throw new ApiError("Your session has ended. Please sign in again.", 401);
  return result;
}

export function synchronizeSessionUser(user: CribbyUser) {
  const session = readSession();
  if (!session) return false;
  saveSession({ ...session, user });
  return true;
}

export async function login(email: string, password: string) {
  const auth = await publicRequest<AuthResponse>("/api/auth/login", {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });
  establishSession(auth);
  return auth;
}

export async function register(payload: RegisterPayload) {
  const auth = await publicRequest<AuthResponse>("/api/auth/register", {
    method: "POST",
    body: JSON.stringify(payload),
  });
  establishSession(auth);
  return auth;
}

export async function restoreSession(): Promise<SessionRestoreResult> {
  const session = readSession();
  if (!session) return { status: "anonymous" };
  try {
    const user = await authenticatedRequest<CribbyUser>("/api/users/me");
    const current = readSession();
    if (!current) return { status: "anonymous" };
    const restored = { ...current, user };
    saveSession(restored);
    return { status: "authenticated", auth: restored };
  } catch (error) {
    if (error instanceof NetworkError) return { status: "recoverable-error", message: error.message };
    if (error instanceof ApiError && (error.status === 429 || error.status >= 500)) {
      return { status: "recoverable-error", message: error.message };
    }
    return { status: "anonymous" };
  }
}

export async function logout() {
  const session = readSession();
  const pendingRefresh = refreshOperation;
  invalidateSession();
  if (!session) return;

  let refreshToken = session.refreshToken;
  if (pendingRefresh) {
    try {
      refreshToken = (await pendingRefresh.promise).refreshToken;
    } catch {
      // The original token remains the best available revocation attempt.
    }
  }
  try {
    await publicRequest<void>("/api/auth/logout", {
      method: "POST",
      body: JSON.stringify({ refreshToken }),
    });
  } catch {
    // Local logout is authoritative even when server revocation is unavailable.
  }
}

export async function changePassword(currentPassword: string, newPassword: string) {
  await authenticatedRequest<void>("/api/users/me/password", {
    method: "PUT",
    body: JSON.stringify({ currentPassword, newPassword }),
  });
}

export function validateRegistrationPasswords(password: string, confirmation: string) {
  if (password.length < 12) return "Password must be at least 12 characters.";
  if (password !== confirmation) return "Passwords do not match.";
  return null;
}

export function getApiBaseUrl() {
  return API_BASE_URL;
}

export const authTestSupport = {
  getSession: readSession,
  reset() {
    sessionEpoch = 0;
    refreshOperation = null;
    sessionStorage.removeItem(SESSION_KEY);
  },
};
