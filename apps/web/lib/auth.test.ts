import { beforeEach, describe, expect, it, vi } from "vitest";

import {
  ApiError,
  authTestSupport,
  changePassword,
  login,
  logout,
  register,
  restoreSession,
  validateRegistrationPasswords,
  type AuthResponse,
  type CribbyUser,
} from "./auth";

const user: CribbyUser = {
  id: 7,
  firstName: "Jordan",
  lastName: "Lee",
  email: "jordan@example.edu",
  userType: "STUDENT",
  verificationBadges: [],
};

function auth(accessToken = "access-1", refreshToken = "refresh-1"): AuthResponse {
  return { accessToken, refreshToken, tokenType: "Bearer", accessTokenExpiresIn: 900, user };
}

function jsonResponse(body: unknown, status = 200) {
  return new Response(status === 204 ? null : JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function storeSession(value = auth()) {
  sessionStorage.setItem("cribby.auth", JSON.stringify(value));
}

function deferred<T>() {
  let resolve!: (value: T) => void;
  let reject!: (reason?: unknown) => void;
  const promise = new Promise<T>((resolvePromise, rejectPromise) => {
    resolve = resolvePromise;
    reject = rejectPromise;
  });
  return { promise, resolve, reject };
}

beforeEach(() => {
  authTestSupport.reset();
  vi.stubGlobal("fetch", vi.fn());
});

describe("registration validation", () => {
  it("rejects short and mismatched passwords", () => {
    expect(validateRegistrationPasswords("too-short", "too-short"))
      .toBe("Password must be at least 12 characters.");
    expect(validateRegistrationPasswords("long-enough-password", "different-password"))
      .toBe("Passwords do not match.");
    expect(validateRegistrationPasswords("long-enough-password", "long-enough-password")).toBeNull();
  });

  it("registers and stores the returned session", async () => {
    vi.mocked(fetch).mockResolvedValueOnce(jsonResponse(auth()));
    await expect(register({
      firstName: "Jordan",
      lastName: "Lee",
      email: "jordan@example.edu",
      password: "long-enough-password",
      userType: "STUDENT",
    })).resolves.toEqual(auth());
    expect(authTestSupport.getSession()).toEqual(auth());
  });
});

describe("login and API failures", () => {
  it("stores a successful login session", async () => {
    vi.mocked(fetch).mockResolvedValueOnce(jsonResponse(auth()));
    await expect(login("jordan@example.edu", "long-enough-password")).resolves.toEqual(auth());
    expect(authTestSupport.getSession()).toEqual(auth());
  });

  it("surfaces an unauthorized response without creating a session", async () => {
    vi.mocked(fetch).mockResolvedValueOnce(jsonResponse({ message: "Invalid email or password" }, 401));
    await expect(login("jordan@example.edu", "wrong-password")).rejects.toMatchObject({
      name: "ApiError",
      status: 401,
      message: "Invalid email or password",
    });
    expect(authTestSupport.getSession()).toBeNull();
  });

  it("reports network failures without exposing request data", async () => {
    vi.mocked(fetch).mockRejectedValueOnce(new TypeError("connection refused"));
    await expect(login("jordan@example.edu", "secret-not-logged")).rejects.toMatchObject({
      name: "NetworkError",
      message: "Cribby cannot reach the API right now. Check the backend and try again.",
    });
  });
});

describe("session restoration and refresh", () => {
  it("restores a session with a valid access token", async () => {
    storeSession();
    vi.mocked(fetch).mockResolvedValueOnce(jsonResponse(user));
    await expect(restoreSession()).resolves.toEqual({ status: "authenticated", auth: auth() });
  });

  it("rotates tokens and retries once after an expired access token", async () => {
    storeSession();
    const rotated = auth("access-2", "refresh-2");
    vi.mocked(fetch)
      .mockResolvedValueOnce(jsonResponse({ message: "expired" }, 401))
      .mockResolvedValueOnce(jsonResponse(rotated))
      .mockResolvedValueOnce(jsonResponse(user));

    await expect(restoreSession()).resolves.toEqual({ status: "authenticated", auth: rotated });
    expect(authTestSupport.getSession()).toEqual(rotated);
    expect(vi.mocked(fetch)).toHaveBeenCalledTimes(3);
    expect(vi.mocked(fetch).mock.calls[1]?.[0]).toBe("http://localhost:8080/api/auth/refresh");
  });

  it("shares one refresh across concurrent unauthorized requests", async () => {
    storeSession();
    const rotated = auth("access-2", "refresh-2");
    const calls: string[] = [];
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const url = String(input);
      calls.push(url);
      if (url.endsWith("/api/auth/refresh")) return jsonResponse(rotated);
      const authorization = new Headers(init?.headers).get("Authorization");
      return authorization === "Bearer access-2" ? jsonResponse(null, 204) : jsonResponse({ message: "expired" }, 401);
    });

    await Promise.all([
      changePassword("old-password", "new-password-123"),
      changePassword("old-password", "new-password-123"),
    ]);
    expect(calls.filter((url) => url.endsWith("/api/auth/refresh"))).toHaveLength(1);
    expect(authTestSupport.getSession()).toEqual(rotated);
  });

  it("clears the session when refresh is rejected", async () => {
    storeSession();
    vi.mocked(fetch)
      .mockResolvedValueOnce(jsonResponse({ message: "expired" }, 401))
      .mockResolvedValueOnce(jsonResponse({ message: "Refresh token is invalid" }, 401));

    await expect(restoreSession()).resolves.toEqual({ status: "anonymous" });
    expect(authTestSupport.getSession()).toBeNull();
  });

  it("preserves the session and returns a retryable result on a network interruption", async () => {
    storeSession();
    vi.mocked(fetch).mockRejectedValueOnce(new TypeError("offline"));

    await expect(restoreSession()).resolves.toEqual({
      status: "recoverable-error",
      message: "Cribby cannot reach the API right now. Check the backend and try again.",
    });
    expect(authTestSupport.getSession()).toEqual(auth());
  });

  it.each([429, 500, 502, 503, 504])("preserves the session for retryable HTTP %s", async (status) => {
    storeSession();
    vi.mocked(fetch).mockResolvedValueOnce(jsonResponse({ message: "Temporarily unavailable" }, status));
    await expect(restoreSession()).resolves.toEqual({ status: "recoverable-error", message: "Temporarily unavailable" });
    expect(authTestSupport.getSession()).toEqual(auth());
  });

  it("times out a hanging request", async () => {
    vi.useFakeTimers();
    vi.mocked(fetch).mockImplementation((_input, init) => new Promise((_resolve, reject) => {
      init?.signal?.addEventListener("abort", () => reject(new DOMException("Aborted", "AbortError")));
    }));
    const request = login("jordan@example.edu", "long-enough-password");
    const rejection = expect(request).rejects.toMatchObject({ name: "NetworkError", message: "The API took too long to respond. Please try again." });
    await vi.advanceTimersByTimeAsync(10_000);
    await rejection;
    vi.useRealTimers();
  });

  it("invalidates the session after the retried request also returns 401", async () => {
    storeSession();
    vi.mocked(fetch)
      .mockResolvedValueOnce(jsonResponse({ message: "expired" }, 401))
      .mockResolvedValueOnce(jsonResponse(auth("access-2", "refresh-2")))
      .mockResolvedValueOnce(jsonResponse({ message: "still unauthorized" }, 401));

    await expect(restoreSession()).resolves.toEqual({ status: "anonymous" });
    expect(authTestSupport.getSession()).toBeNull();
    expect(vi.mocked(fetch)).toHaveBeenCalledTimes(3);
  });
});

describe("logout and password changes", () => {
  it("clears locally immediately and bounds a hanging revocation request", async () => {
    vi.useFakeTimers();
    storeSession();
    vi.mocked(fetch).mockImplementation((_input, init) => new Promise((_resolve, reject) => {
      init?.signal?.addEventListener("abort", () => reject(new DOMException("Aborted", "AbortError")));
    }));
    const signingOut = logout();
    expect(authTestSupport.getSession()).toBeNull();
    await vi.advanceTimersByTimeAsync(10_000);
    await expect(signingOut).resolves.toBeUndefined();
    vi.useRealTimers();
  });

  it("clears local state and attempts refresh-token revocation", async () => {
    storeSession();
    vi.mocked(fetch).mockResolvedValueOnce(jsonResponse(null, 204));
    await logout();
    expect(authTestSupport.getSession()).toBeNull();
    expect(vi.mocked(fetch)).toHaveBeenCalledWith(
      "http://localhost:8080/api/auth/logout",
      expect.objectContaining({ body: JSON.stringify({ refreshToken: "refresh-1" }) }),
    );
  });

  it("does not allow an in-flight refresh to restore a logged-out session", async () => {
    storeSession();
    const refresh = deferred<Response>();
    vi.mocked(fetch)
      .mockResolvedValueOnce(jsonResponse({ message: "expired" }, 401))
      .mockReturnValueOnce(refresh.promise)
      .mockResolvedValueOnce(jsonResponse(null, 204));

    const passwordChange = changePassword("old-password", "new-password-123");
    await vi.waitFor(() => expect(vi.mocked(fetch)).toHaveBeenCalledTimes(2));
    const loggingOut = logout();
    refresh.resolve(jsonResponse(auth("access-2", "refresh-2")));

    await expect(passwordChange).rejects.toBeInstanceOf(ApiError);
    await loggingOut;
    expect(authTestSupport.getSession()).toBeNull();
    expect(vi.mocked(fetch).mock.calls[2]?.[1]).toEqual(expect.objectContaining({
      body: JSON.stringify({ refreshToken: "refresh-2" }),
    }));
  });

  it("sends password changes with authentication and can invalidate the session by logout", async () => {
    storeSession();
    vi.mocked(fetch)
      .mockResolvedValueOnce(jsonResponse(null, 204))
      .mockResolvedValueOnce(jsonResponse(null, 204));

    await changePassword("old-password", "new-password-123");
    expect(authTestSupport.getSession()).toEqual(auth());
    await logout();
    expect(authTestSupport.getSession()).toBeNull();
  });
});
