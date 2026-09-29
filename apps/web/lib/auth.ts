export type CribbyUser = {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  phoneNumber?: string | null;
  universityName?: string | null;
  userType: "STUDENT" | "ALUMNI" | "INCOMING_STUDENT" | "OTHER";
  profilePhotoUrl?: string | null;
  bio?: string | null;
  gender?: string | null;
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
};

const API_BASE_URL = (process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080").replace(/\/$/, "");
const SESSION_KEY = "cribby.auth";

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers: {
      Accept: "application/json",
      "Content-Type": "application/json",
      ...options.headers,
    },
  });

  if (!response.ok) {
    const body = await response.json().catch(() => null) as { message?: string } | null;
    throw new Error(body?.message ?? `Request failed with status ${response.status}`);
  }

  return response.status === 204 ? undefined as T : response.json() as Promise<T>;
}

function saveSession(auth: AuthResponse) {
  sessionStorage.setItem(SESSION_KEY, JSON.stringify(auth));
}

export async function login(email: string, password: string) {
  const auth = await request<AuthResponse>("/api/auth/login", {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });
  saveSession(auth);
  return auth;
}

export async function register(payload: RegisterPayload) {
  const auth = await request<AuthResponse>("/api/auth/register", {
    method: "POST",
    body: JSON.stringify(payload),
  });
  saveSession(auth);
  return auth;
}

export async function restoreSession() {
  const raw = sessionStorage.getItem(SESSION_KEY);
  if (!raw) return null;

  try {
    const auth = JSON.parse(raw) as AuthResponse;
    const user = await request<CribbyUser>("/api/users/me", {
      headers: { Authorization: `Bearer ${auth.accessToken}` },
    });
    const refreshed = { ...auth, user };
    saveSession(refreshed);
    return refreshed;
  } catch {
    sessionStorage.removeItem(SESSION_KEY);
    return null;
  }
}

export async function logout() {
  const raw = sessionStorage.getItem(SESSION_KEY);
  sessionStorage.removeItem(SESSION_KEY);
  if (!raw) return;

  try {
    const auth = JSON.parse(raw) as AuthResponse;
    await request<void>("/api/auth/logout", {
      method: "POST",
      body: JSON.stringify({ refreshToken: auth.refreshToken }),
    });
  } catch {
    // The local session is already cleared even if the API is unavailable.
  }
}

export async function changePassword(currentPassword: string, newPassword: string) {
  const raw = sessionStorage.getItem(SESSION_KEY);
  if (!raw) throw new Error("Your session has expired. Please sign in again.");
  const auth = JSON.parse(raw) as AuthResponse;
  await request<void>("/api/users/me/password", {
    method: "PUT",
    headers: { Authorization: `Bearer ${auth.accessToken}` },
    body: JSON.stringify({ currentPassword, newPassword }),
  });
}

export function getApiBaseUrl() {
  return API_BASE_URL;
}
