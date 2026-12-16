// Klient REST API backendu SmartPlan AI.
(function () {
  const TOKEN_KEY = "spai_token";
  const USER_KEY = "spai_user";

  class ApiError extends Error {
    constructor(status, message) {
      super(message);
      this.status = status;
    }
  }

  const FALLBACK_MESSAGES = {
    400: "Nieprawidłowe dane.",
    401: "Sesja wygasła. Zaloguj się ponownie.",
    403: "Brak dostępu.",
    404: "Nie znaleziono.",
    409: "Konflikt danych.",
    500: "Błąd serwera. Spróbuj ponownie później."
  };

  function storageGet(key) {
    try {
      return localStorage.getItem(key);
    } catch {
      return null;
    }
  }

  function storageSet(key, value) {
    try {
      if (value === null) localStorage.removeItem(key);
      else localStorage.setItem(key, value);
    } catch {
      /* przeglądarka może blokować localStorage */
    }
  }

  const session = {
    get token() {
      return storageGet(TOKEN_KEY);
    },
    get user() {
      const raw = storageGet(USER_KEY);
      if (!raw) return null;
      try {
        return JSON.parse(raw);
      } catch {
        return null;
      }
    },
    save(auth) {
      storageSet(TOKEN_KEY, auth.token);
      storageSet(USER_KEY, JSON.stringify(auth.user || null));
    },
    clear() {
      storageSet(TOKEN_KEY, null);
      storageSet(USER_KEY, null);
    }
  };

  async function readError(response) {
    let message = "";
    try {
      const text = await response.text();
      if (text) {
        try {
          const data = JSON.parse(text);
          message = data.message || data.error || "";
        } catch {
          message = text.length < 300 ? text : "";
        }
      }
    } catch {
      /* ignorujemy */
    }
    // Domyślne komunikaty Springa są po angielsku i mało pomocne dla użytkownika.
    if (!message || /^(Bad Request|Unauthorized|Forbidden|Not Found|Internal Server Error)$/i.test(message)) {
      message = FALLBACK_MESSAGES[response.status] || `Błąd HTTP ${response.status}`;
    }
    return new ApiError(response.status, message);
  }

  async function request(path, { method = "GET", body, auth = true, signal } = {}) {
    const headers = { Accept: "application/json" };
    if (body !== undefined) headers["Content-Type"] = "application/json";
    if (auth && session.token) headers.Authorization = `Bearer ${session.token}`;

    let response;
    try {
      response = await fetch(`${window.SPAI_CONFIG.apiBaseUrl}${path}`, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
        signal
      });
    } catch (error) {
      if (error && error.name === "AbortError") throw error; // anulowane przez użytkownika
      throw new ApiError(0, "Brak połączenia z serwerem. Czy backend jest uruchomiony?");
    }

    if (!response.ok) {
      const error = await readError(response);
      if (auth && response.status === 401) {
        session.clear();
        window.dispatchEvent(new CustomEvent("spai:unauthorized"));
      }
      throw error;
    }

    if (response.status === 204) return null;
    const text = await response.text();
    return text ? JSON.parse(text) : null;
  }

  window.SpaiApi = {
    ApiError,
    session,

    async login(email, password) {
      const data = await request("/auth/login", {
        method: "POST",
        body: { email, password },
        auth: false
      });
      session.save(data);
      return data;
    },

    async register(lastName, email, password) {
      const data = await request("/auth/register", {
        method: "POST",
        body: { lastName, email, password },
        auth: false
      });
      session.save(data);
      return data;
    },

    me() {
      return request("/auth/me");
    },

    logout() {
      session.clear();
    },

    getTasks() {
      return request("/tasks");
    },

    saveTasks(tasks) {
      return request("/tasks/batch", { method: "PUT", body: tasks });
    },

    // extra: { busy, previousPlan, change }, signal: AbortSignal do anulowania
    generatePlan(prompt, clarification, extra = {}, signal) {
      return request("/plans/generate", {
        method: "POST",
        body: {
          prompt,
          clarification: clarification || "",
          busy: extra.busy || [],
          previousPlan: extra.previousPlan || null,
          change: extra.change || null
        },
        signal
      });
    },

    getHistory() {
      return request("/plans/history");
    },

    archivePlan(title) {
      return request("/plans/archive", { method: "POST", body: { title } });
    },

    getSettings() {
      return request("/settings");
    },

    saveAiKey(key) {
      return request("/settings/ai-key", { method: "PUT", body: { key } });
    },

    removeAiKey() {
      return request("/settings/ai-key", { method: "DELETE" });
    },

    shutdownApp() {
      return request("/app/shutdown", { method: "POST" });
    },

    deletePlan(id) {
      return request(`/plans/history/${encodeURIComponent(id)}`, { method: "DELETE" });
    }
  };
})();
