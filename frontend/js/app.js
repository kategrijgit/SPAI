// SmartPlan AI — aplikacja jednostronicowa (kalendarz, generator AI, historia).
(function () {
  const api = window.SpaiApi;
  const app = document.getElementById("app");

  const state = {
    tasks: [],
    tasksLoaded: false,
    weekStart: startOfWeek(new Date()),
    history: null,
    generator: {
      prompt: "",
      clarification: "",
      questions: null,
      tasks: null,
      selected: new Set(),
      error: "",
      loading: false,
      change: "",
      pending: {},
      controller: null
    }
  };

  // ---------- Narzędzia ----------

  function esc(value) {
    return String(value ?? "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function pad(n) {
    return String(n).padStart(2, "0");
  }

  function toISODate(date) {
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
  }

  function parseISODate(value) {
    const [y, m, d] = String(value).split("-").map(Number);
    return new Date(y, m - 1, d);
  }

  function addDays(date, days) {
    const copy = new Date(date);
    copy.setDate(copy.getDate() + days);
    return copy;
  }

  function startOfWeek(date) {
    const d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
    const shift = (d.getDay() + 6) % 7; // poniedziałek = 0
    return addDays(d, -shift);
  }

  function toMinutes(time) {
    const [h, m] = String(time || "0:0").split(":").map(Number);
    return h * 60 + m;
  }

  const fmtWeekday = new Intl.DateTimeFormat("pl-PL", { weekday: "short" });
  const fmtDayMonth = new Intl.DateTimeFormat("pl-PL", { day: "numeric", month: "short" });
  const fmtLongDate = new Intl.DateTimeFormat("pl-PL", { weekday: "long", day: "numeric", month: "long" });
  const fmtDateTime = new Intl.DateTimeFormat("pl-PL", { dateStyle: "medium", timeStyle: "short" });

  function capitalize(text) {
    return text ? text.charAt(0).toUpperCase() + text.slice(1) : text;
  }

  function formatTimestamp(value) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? String(value || "") : fmtDateTime.format(date);
  }

  function plural(n, one, few, many) {
    if (n === 1) return one;
    const lastTwo = n % 100;
    const last = n % 10;
    if (last >= 2 && last <= 4 && (lastTwo < 12 || lastTwo > 14)) return few;
    return many;
  }

  function sortTasks(tasks) {
    return [...tasks].sort((a, b) =>
      a.date === b.date ? toMinutes(a.start) - toMinutes(b.start) : a.date < b.date ? -1 : 1
    );
  }

  // Zwraca zbiór kluczy zadań, które nakładają się czasowo z innymi zadaniami tego samego dnia.
  function findConflicts(tasks, keyOf = (t) => t.id) {
    const byDate = new Map();
    for (const task of tasks) {
      if (!byDate.has(task.date)) byDate.set(task.date, []);
      byDate.get(task.date).push(task);
    }
    const conflicts = new Set();
    for (const list of byDate.values()) {
      const sorted = sortTasks(list);
      for (let i = 0; i < sorted.length; i++) {
        for (let j = i + 1; j < sorted.length; j++) {
          if (toMinutes(sorted[j].start) >= toMinutes(sorted[i].end)) break;
          conflicts.add(keyOf(sorted[i]));
          conflicts.add(keyOf(sorted[j]));
        }
      }
    }
    return conflicts;
  }

  function toast(message, kind = "info") {
    const stack = document.getElementById("toasts");
    const el = document.createElement("div");
    el.className = `toast toast--${kind}`;
    el.textContent = message;
    stack.appendChild(el);
    setTimeout(() => el.classList.add("toast--out"), 3600);
    setTimeout(() => el.remove(), 4000);
  }

  // Przycisk wymagający drugiego kliknięcia (bez okien alert/confirm).
  function armConfirm(button, confirmLabel, action) {
    if (button.dataset.armed === "1") {
      button.dataset.armed = "";
      action();
      return;
    }
    const original = button.textContent;
    button.dataset.armed = "1";
    button.textContent = confirmLabel;
    button.classList.add("is-armed");
    setTimeout(() => {
      if (button.isConnected && button.dataset.armed === "1") {
        button.dataset.armed = "";
        button.textContent = original;
        button.classList.remove("is-armed");
      }
    }, 3500);
  }

  function setBusy(button, busy, busyLabel) {
    if (!button) return;
    if (busy) {
      button.dataset.label = button.textContent;
      button.textContent = busyLabel || "Chwileczkę…";
      button.disabled = true;
    } else {
      button.textContent = button.dataset.label || button.textContent;
      button.disabled = false;
    }
  }

  // ---------- Zadania (zapis na serwerze) ----------

  let saveChain = Promise.resolve();

  // Zapisuje pełną listę zadań. Nowe zadania mają id = null; serwer nadaje im identyfikatory.
  function persistTasks(nextTasks) {
    const payload = nextTasks.map((t) => ({
      id: t.id || null,
      title: t.title,
      date: t.date,
      start: t.start,
      end: t.end,
      note: t.note || "",
      done: Boolean(t.done)
    }));
    const run = saveChain.then(async () => {
      const saved = await api.saveTasks(payload);
      state.tasks = saved;
      return saved;
    });
    saveChain = run.catch(() => {});
    return run;
  }

  async function loadTasks(force = false) {
    if (state.tasksLoaded && !force) return state.tasks;
    state.tasks = await api.getTasks();
    state.tasksLoaded = true;
    return state.tasks;
  }

  async function updateTasks(nextTasks, successMessage) {
    try {
      await persistTasks(nextTasks);
      if (successMessage) toast(successMessage, "success");
      return true;
    } catch (error) {
      toast(error.message, "error");
      try {
        await loadTasks(true);
      } catch {
        /* komunikat już wyświetlony */
      }
      return false;
    } finally {
      if (currentRoute() === "kalendarz") renderCalendar();
    }
  }

  // ---------- Routing ----------

  const ROUTES = ["kalendarz", "generator", "historia", "ustawienia"];

  function currentRoute() {
    const route = location.hash.replace(/^#\/?/, "");
    return route || "kalendarz";
  }

  function render() {
    const loggedIn = Boolean(api.session.token);
    const route = currentRoute();
    document.getElementById("topbar").classList.toggle("hidden", !loggedIn);

    if (!loggedIn) {
      if (route !== "logowanie" && route !== "rejestracja") {
        location.replace("#/logowanie");
        return;
      }
      renderAuth(route);
      return;
    }

    if (!ROUTES.includes(route)) {
      location.replace("#/kalendarz");
      return;
    }

    const user = api.session.user;
    document.getElementById("user-name").textContent = user ? user.lastName || user.email : "";
    document.querySelectorAll(".nav__link").forEach((link) => {
      link.classList.toggle("is-active", link.dataset.route === route);
    });

    if (route === "kalendarz") showCalendar();
    else if (route === "generator") renderGenerator();
    else if (route === "historia") showHistory();
    else if (route === "ustawienia") showSettings();
  }

  function renderLoading(text = "Ładowanie…") {
    app.innerHTML = `<div class="loading"><span class="spinner"></span>${esc(text)}</div>`;
  }

  function renderFailure(message, retry) {
    app.innerHTML = `
      <section class="page">
        <div class="empty-state">
          <h2>Coś poszło nie tak</h2>
          <p>${esc(message)}</p>
          <button type="button" class="btn btn--primary" id="retry-btn">Spróbuj ponownie</button>
        </div>
      </section>`;
    document.getElementById("retry-btn").addEventListener("click", retry);
  }

  // ---------- Logowanie / rejestracja ----------

  function renderAuth(route) {
    const isRegister = route === "rejestracja";
    app.innerHTML = `
      <section class="auth">
        <div class="auth__intro">
          <span class="brand__mark brand__mark--large">S</span>
          <h1>SmartPlan <em>AI</em></h1>
          <p>Opisz swój tydzień zwykłymi słowami, a sztuczna inteligencja ułoży z tego plan w kalendarzu.</p>
          <ul class="auth__points">
            <li>Kalendarz tygodniowy z wykrywaniem kolizji</li>
            <li>Generator planów AI z pytaniami doprecyzowującymi</li>
            <li>Archiwum planów i postępów</li>
          </ul>
        </div>
        <div class="card auth__card">
          <div class="tabs" role="tablist">
            <a href="#/logowanie" class="tabs__tab ${isRegister ? "" : "is-active"}" role="tab">Logowanie</a>
            <a href="#/rejestracja" class="tabs__tab ${isRegister ? "is-active" : ""}" role="tab">Rejestracja</a>
          </div>
          <form id="auth-form" class="stack" novalidate>
            ${isRegister ? `
            <label class="field">
              <span>Nazwisko</span>
              <input type="text" name="lastName" autocomplete="family-name" maxlength="100" required />
            </label>` : ""}
            <label class="field">
              <span>E-mail</span>
              <input type="email" name="email" autocomplete="email" maxlength="254" required />
            </label>
            <label class="field">
              <span>Hasło</span>
              <input type="password" name="password" autocomplete="${isRegister ? "new-password" : "current-password"}"
                     minlength="${isRegister ? 6 : 1}" maxlength="128" required />
              ${isRegister ? `<small class="muted">Minimum 6 znaków.</small>` : ""}
            </label>
            <p class="form-error hidden" id="auth-error"></p>
            <button type="submit" class="btn btn--primary btn--block" id="auth-submit">
              ${isRegister ? "Załóż konto" : "Zaloguj się"}
            </button>
          </form>
        </div>
      </section>`;

    const form = document.getElementById("auth-form");
    const errorEl = document.getElementById("auth-error");
    form.querySelector("input").focus();

    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      const data = Object.fromEntries(new FormData(form));
      const email = String(data.email || "").trim();
      const password = String(data.password || "");
      const lastName = String(data.lastName || "").trim();

      let problem = "";
      if (isRegister && !lastName) problem = "Podaj nazwisko.";
      else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) problem = "Podaj poprawny adres e-mail.";
      else if (!password) problem = "Podaj hasło.";
      else if (isRegister && password.length < 6) problem = "Hasło musi mieć co najmniej 6 znaków.";
      if (problem) {
        errorEl.textContent = problem;
        errorEl.classList.remove("hidden");
        return;
      }

      const button = document.getElementById("auth-submit");
      setBusy(button, true, isRegister ? "Tworzenie konta…" : "Logowanie…");
      errorEl.classList.add("hidden");
      try {
        if (isRegister) await api.register(lastName, email, password);
        else await api.login(email, password);
        resetUserState();
        location.hash = "#/kalendarz";
      } catch (error) {
        errorEl.textContent = error.status === 401 ? "Nieprawidłowy e-mail lub hasło." : error.message;
        errorEl.classList.remove("hidden");
        setBusy(button, false);
      }
    });
  }

  function resetUserState() {
    state.tasks = [];
    state.tasksLoaded = false;
    state.history = null;
    state.weekStart = startOfWeek(new Date());
    if (state.generator.controller) state.generator.controller.abort();
    Object.assign(state.generator, {
      prompt: "",
      clarification: "",
      questions: null,
      tasks: null,
      selected: new Set(),
      error: "",
      loading: false,
      change: "",
      pending: {},
      controller: null
    });
  }

  // ---------- Kalendarz ----------

  async function showCalendar() {
    if (!state.tasksLoaded) {
      renderLoading("Wczytywanie zadań…");
      try {
        await loadTasks();
      } catch (error) {
        if (api.session.token) renderFailure(error.message, showCalendar);
        return;
      }
    }
    if (currentRoute() === "kalendarz") renderCalendar();
  }

  function renderCalendar() {
    const weekStart = state.weekStart;
    const days = Array.from({ length: 7 }, (_, i) => addDays(weekStart, i));
    const todayIso = toISODate(new Date());
    const weekIsos = new Set(days.map(toISODate));
    const weekTasks = state.tasks.filter((t) => weekIsos.has(t.date));
    const doneCount = weekTasks.filter((t) => t.done).length;
    const conflicts = findConflicts(state.tasks);
    const weekHasConflict = weekTasks.some((t) => conflicts.has(t.id));
    const percent = weekTasks.length ? Math.round((doneCount / weekTasks.length) * 100) : 0;
    const rangeLabel = `${fmtDayMonth.format(days[0])} – ${fmtDayMonth.format(days[6])} ${days[6].getFullYear()}`;

    const columns = days
      .map((day) => {
        const iso = toISODate(day);
        const tasks = sortTasks(state.tasks.filter((t) => t.date === iso));
        const cards = tasks
          .map(
            (t) => `
            <article class="task ${t.done ? "is-done" : ""} ${conflicts.has(t.id) ? "is-conflict" : ""}"
                     data-id="${esc(t.id)}" tabindex="0" aria-label="${esc(t.title)}, ${esc(t.start)}–${esc(t.end)}">
              <label class="task__check" title="Oznacz jako wykonane">
                <input type="checkbox" data-toggle="${esc(t.id)}" ${t.done ? "checked" : ""} />
              </label>
              <div class="task__body">
                <span class="task__time">${esc(t.start)}–${esc(t.end)}</span>
                <span class="task__title">${esc(t.title)}</span>
                ${t.note ? `<span class="task__note">${esc(t.note)}</span>` : ""}
                ${conflicts.has(t.id) ? `<span class="task__flag">Kolizja</span>` : ""}
              </div>
            </article>`
          )
          .join("");
        return `
          <div class="day ${iso === todayIso ? "is-today" : ""}">
            <div class="day__head">
              <span class="day__name">${esc(capitalize(fmtWeekday.format(day)))}</span>
              <span class="day__date">${esc(fmtDayMonth.format(day))}</span>
              <button type="button" class="day__add" data-add="${iso}" aria-label="Dodaj zadanie ${esc(fmtLongDate.format(day))}">+</button>
            </div>
            <div class="day__tasks">${cards || `<p class="day__empty">Wolne</p>`}</div>
          </div>`;
      })
      .join("");

    app.innerHTML = `
      <section class="page">
        <div class="page-head">
          <div>
            <h1>Mój tydzień</h1>
            <p class="muted">${esc(rangeLabel)}</p>
          </div>
          <div class="toolbar">
            <div class="segmented">
              <button type="button" class="btn btn--ghost btn--icon" id="week-prev" aria-label="Poprzedni tydzień">‹</button>
              <button type="button" class="btn btn--ghost" id="week-today">Dziś</button>
              <button type="button" class="btn btn--ghost btn--icon" id="week-next" aria-label="Następny tydzień">›</button>
            </div>
            <button type="button" class="btn btn--primary" id="add-task">+ Dodaj zadanie</button>
          </div>
        </div>

        <div class="stats">
          <div class="stats__item"><strong>${weekTasks.length}</strong> ${plural(weekTasks.length, "zadanie", "zadania", "zadań")} w tym tygodniu</div>
          <div class="stats__item"><strong>${doneCount}</strong> ${plural(doneCount, "wykonane", "wykonane", "wykonanych")}</div>
          <div class="progress" aria-label="Postęp tygodnia ${percent}%"><span style="width:${percent}%"></span></div>
          <span class="muted">${percent}%</span>
        </div>

        ${weekHasConflict ? `<div class="banner banner--warn">Uwaga: niektóre zadania w tym tygodniu nakładają się w czasie.</div>` : ""}

        <div class="week">${columns}</div>

        ${state.tasks.length === 0 ? `
          <div class="hint">
            Kalendarz jest pusty. Dodaj zadanie ręcznie albo
            <a href="#/generator">wygeneruj plan z pomocą AI</a>.
          </div>` : ""}
      </section>`;

    document.getElementById("week-prev").onclick = () => {
      state.weekStart = addDays(state.weekStart, -7);
      renderCalendar();
    };
    document.getElementById("week-next").onclick = () => {
      state.weekStart = addDays(state.weekStart, 7);
      renderCalendar();
    };
    document.getElementById("week-today").onclick = () => {
      state.weekStart = startOfWeek(new Date());
      renderCalendar();
    };
    document.getElementById("add-task").onclick = () => {
      const todayInWeek = weekIsos.has(todayIso) ? todayIso : toISODate(weekStart);
      openTaskModal(null, todayInWeek);
    };

    app.querySelectorAll("[data-add]").forEach((btn) => {
      btn.addEventListener("click", () => openTaskModal(null, btn.dataset.add));
    });

    app.querySelectorAll("[data-toggle]").forEach((box) => {
      box.addEventListener("click", (event) => event.stopPropagation());
      box.addEventListener("change", () => {
        const id = box.dataset.toggle;
        const next = state.tasks.map((t) => (t.id === id ? { ...t, done: box.checked } : t));
        state.tasks = next;
        renderCalendar();
        updateTasks(next);
      });
    });

    app.querySelectorAll(".task").forEach((card) => {
      const open = () => {
        const task = state.tasks.find((t) => t.id === card.dataset.id);
        if (task) openTaskModal(task);
      };
      card.addEventListener("click", open);
      card.addEventListener("keydown", (event) => {
        if (event.key === "Enter" && event.target === card) open();
      });
    });
  }

  // ---------- Okno zadania ----------

  const modal = document.getElementById("task-modal");
  const taskForm = document.getElementById("task-form");
  const taskError = document.getElementById("task-form-error");
  const deleteBtn = document.getElementById("task-delete-btn");
  let editingId = null;

  function openTaskModal(task, date) {
    editingId = task ? task.id : null;
    document.getElementById("task-modal-title").textContent = task ? "Edytuj zadanie" : "Nowe zadanie";
    taskForm.title.value = task ? task.title : "";
    taskForm.date.value = task ? task.date : date || toISODate(new Date());
    taskForm.start.value = task ? task.start : "09:00";
    taskForm.end.value = task ? task.end : "10:00";
    taskForm.note.value = task ? task.note || "" : "";
    taskForm.done.checked = task ? Boolean(task.done) : false;
    taskError.classList.add("hidden");
    deleteBtn.classList.toggle("hidden", !task);
    deleteBtn.dataset.armed = "";
    deleteBtn.textContent = "Usuń";
    deleteBtn.classList.remove("is-armed");
    modal.showModal();
    taskForm.title.focus();
  }

  document.getElementById("task-cancel-btn").addEventListener("click", () => modal.close());

  modal.addEventListener("click", (event) => {
    if (event.target === modal) modal.close();
  });

  taskForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const values = {
      title: taskForm.title.value.trim(),
      date: taskForm.date.value,
      start: taskForm.start.value,
      end: taskForm.end.value,
      note: taskForm.note.value.trim(),
      done: taskForm.done.checked
    };
    let problem = "";
    if (!values.title) problem = "Podaj nazwę zadania.";
    else if (!values.date) problem = "Wybierz datę.";
    else if (!values.start || !values.end) problem = "Podaj godziny.";
    else if (toMinutes(values.end) <= toMinutes(values.start)) problem = "Godzina zakończenia musi być późniejsza niż rozpoczęcia.";
    if (problem) {
      taskError.textContent = problem;
      taskError.classList.remove("hidden");
      return;
    }

    const next = editingId
      ? state.tasks.map((t) => (t.id === editingId ? { ...t, ...values } : t))
      : [...state.tasks, { id: null, ...values }];

    const saveBtn = document.getElementById("task-save-btn");
    setBusy(saveBtn, true, "Zapisywanie…");
    const ok = await updateTasks(next, editingId ? "Zadanie zaktualizowane." : "Zadanie dodane.");
    setBusy(saveBtn, false);
    if (ok) {
      modal.close();
      const weekOfTask = startOfWeek(parseISODate(values.date));
      if (weekOfTask.getTime() !== state.weekStart.getTime()) {
        state.weekStart = weekOfTask;
        if (currentRoute() === "kalendarz") renderCalendar();
      }
    }
  });

  deleteBtn.addEventListener("click", () => {
    armConfirm(deleteBtn, "Na pewno usunąć?", async () => {
      const next = state.tasks.filter((t) => t.id !== editingId);
      modal.close();
      await updateTasks(next, "Zadanie usunięte.");
    });
  });

  // ---------- Generator AI ----------

  const EXAMPLES = [
    "Zaplanuj mi naukę do sesji na ten tydzień. Mam egzaminy z analizy matematycznej i baz danych, jestem wolny po 16:00.",
    "Ułóż plan na jutro: rano siłownia, praca nad projektem SPAI 3 godziny, zakupy i wieczorem czytanie.",
    "Pomóż mi rozplanować przygotowanie prezentacji na piątek, mam po 2 godziny dziennie."
  ];

  function renderGenerator() {
    const g = state.generator;
    const existingConflicts = g.tasks ? previewConflicts(g.tasks) : new Set();

    app.innerHTML = `
      <section class="page page--narrow">
        <div class="page-head">
          <div>
            <h1>Generator planu AI</h1>
            <p class="muted">Opisz, co chcesz zrobić i kiedy masz czas. AI ułoży plan, który możesz dodać do kalendarza.</p>
          </div>
        </div>

        <form class="card stack" id="gen-form">
          <label class="field">
            <span>Czego potrzebujesz?</span>
            <textarea name="prompt" rows="5" maxlength="4000" placeholder="np. Zaplanuj mi tydzień nauki, jestem wolny po 17:00…">${esc(g.prompt)}</textarea>
          </label>
          <div class="chips" aria-label="Przykłady">
            ${EXAMPLES.map((ex, i) => `<button type="button" class="chip" data-example="${i}">${esc(ex.slice(0, 48))}…</button>`).join("")}
          </div>
          <div class="row">
            <span class="muted small">Generowanie może potrwać do kilkudziesięciu sekund.</span>
            <span class="spacer"></span>
            <button type="submit" class="btn btn--primary" id="gen-submit" ${g.loading ? "disabled" : ""}>
              ${g.loading ? "Generowanie…" : "Generuj plan"}
            </button>
          </div>
        </form>

        ${g.loading ? `
          <div class="loading">
            <span class="spinner"></span>${g.pending.change ? "AI poprawia plan…" : "AI układa plan…"}
            <button type="button" class="btn btn--ghost btn--small" id="gen-cancel">Anuluj</button>
          </div>` : ""}

        ${g.error && !g.loading ? `<div class="banner banner--error">${esc(g.error)}${
          /klucza OpenRouter/i.test(g.error) ? ` <a href="#/ustawienia">Przejdź do ustawień</a>` : ""}</div>` : ""}

        ${g.questions && !g.loading ? `
          <form class="card stack card--accent" id="clarify-form">
            <h2>AI potrzebuje kilku szczegółów</h2>
            <ol class="questions">${g.questions.map((q) => `<li>${esc(q)}</li>`).join("")}</ol>
            <label class="field">
              <span>Twoja odpowiedź</span>
              <textarea name="clarification" rows="3" maxlength="2000" placeholder="Odpowiedz na pytania powyżej…">${esc(g.clarification)}</textarea>
            </label>
            <div class="row">
              <span class="spacer"></span>
              <button type="button" class="btn btn--ghost" id="clarify-cancel">Anuluj</button>
              <button type="submit" class="btn btn--primary">Wyślij odpowiedź</button>
            </div>
          </form>` : ""}

        ${g.tasks && !g.loading ? renderPreview(g, existingConflicts) : ""}
      </section>`;

    const form = document.getElementById("gen-form");
    form.prompt.addEventListener("input", () => {
      g.prompt = form.prompt.value;
    });
    app.querySelectorAll("[data-example]").forEach((chip) => {
      chip.addEventListener("click", () => {
        g.prompt = EXAMPLES[Number(chip.dataset.example)];
        form.prompt.value = g.prompt;
        form.prompt.focus();
      });
    });
    form.addEventListener("submit", (event) => {
      event.preventDefault();
      g.prompt = form.prompt.value.trim();
      if (!g.prompt) {
        g.error = "Najpierw opisz, czego potrzebujesz.";
        renderGenerator();
        return;
      }
      g.clarification = "";
      g.tasks = null;
      runGeneration();
    });

    const cancelBtn = document.getElementById("gen-cancel");
    if (cancelBtn) cancelBtn.onclick = () => cancelGeneration();

    const clarifyForm = document.getElementById("clarify-form");
    if (clarifyForm) {
      clarifyForm.clarification.focus();
      clarifyForm.addEventListener("submit", (event) => {
        event.preventDefault();
        const answer = clarifyForm.clarification.value.trim();
        if (!answer) {
          clarifyForm.clarification.focus();
          return;
        }
        g.clarification = g.clarification ? `${g.clarification}\n${answer}` : answer;
        runGeneration(g.pending);
      });
      document.getElementById("clarify-cancel").onclick = () => cancelGeneration();
    }

    // Podgląd jest ukryty podczas ładowania i przy pustym planie.
    if (g.tasks && document.getElementById("change-form")) bindPreview(g);
  }

  function previewConflicts(generated) {
    // Kolizje nowych zadań z istniejącymi zadaniami lub między sobą.
    const combined = [
      ...state.tasks.map((t) => ({ ...t, key: `old-${t.id}` })),
      ...generated.map((t, i) => ({ ...t, key: `new-${i}` }))
    ];
    return findConflicts(combined, (t) => t.key);
  }

  function renderPreview(g, conflicts) {
    if (g.tasks.length === 0) {
      return `<div class="banner banner--warn">AI nie zaproponowało żadnych zadań. Spróbuj opisać plan dokładniej.</div>`;
    }
    const groups = new Map();
    g.tasks.forEach((task, index) => {
      if (!groups.has(task.date)) groups.set(task.date, []);
      groups.get(task.date).push({ task, index });
    });
    const sortedDates = [...groups.keys()].sort();
    const anyConflict = g.tasks.some((_, i) => conflicts.has(`new-${i}`));
    const clashing = clashingTasks(pickedTasks(g));

    return `
      <div class="card stack" id="preview">
        <div class="row">
          <h2>Proponowany plan</h2>
          <span class="spacer"></span>
          <span class="muted small">${g.selected.size} z ${g.tasks.length} zaznaczonych</span>
        </div>
        ${anyConflict ? `<div class="banner banner--warn">Część zadań koliduje z tym, co już masz w kalendarzu (oznaczone na czerwono).</div>` : ""}
        ${sortedDates
          .map(
            (date) => `
          <div class="preview-day">
            <h3>${esc(capitalize(fmtLongDate.format(parseISODate(date))))}</h3>
            ${groups
              .get(date)
              .sort((a, b) => toMinutes(a.task.start) - toMinutes(b.task.start))
              .map(
                ({ task, index }) => `
              <label class="preview-task ${conflicts.has(`new-${index}`) ? "is-conflict" : ""}">
                <input type="checkbox" data-pick="${index}" ${g.selected.has(index) ? "checked" : ""} />
                <span class="task__time">${esc(task.start)}–${esc(task.end)}</span>
                <span class="preview-task__title">${esc(task.title)}${task.note ? `<small>${esc(task.note)}</small>` : ""}</span>
              </label>`
              )
              .join("")}
          </div>`
          )
          .join("")}
        <form class="row row--wrap" id="change-form">
          <label class="field field--grow">
            <span>Popraw plan</span>
            <input type="text" name="change" maxlength="1000" value="${esc(g.change)}"
                   placeholder="np. przesuń basen na 18:00, dodaj przerwę po obiedzie" />
          </label>
          <button type="submit" class="btn btn--ghost">Popraw</button>
        </form>
        <div class="row row--wrap row--end">
          <button type="button" class="btn btn--ghost" id="regen-btn">Wygeneruj ponownie</button>
          <button type="button" class="btn btn--danger-ghost" id="discard-btn">Odrzuć</button>
          <span class="spacer"></span>
          ${clashing.length ? `<button type="button" class="btn btn--ghost" id="replace-clashing-btn">Zastąp tylko kolidujące (${clashing.length})</button>` : ""}
          <button type="button" class="btn btn--ghost" id="replace-btn" ${g.selected.size ? "" : "disabled"}>Zastąp cały kalendarz</button>
        </div>
        <div class="row row--end">
          <button type="button" class="btn btn--primary" id="accept-btn" ${g.selected.size ? "" : "disabled"}>Dodaj do kalendarza</button>
        </div>
      </div>`;
  }

  function bindPreview(g) {
    app.querySelectorAll("[data-pick]").forEach((box) => {
      box.addEventListener("change", () => {
        const index = Number(box.dataset.pick);
        if (box.checked) g.selected.add(index);
        else g.selected.delete(index);
        renderGenerator();
      });
    });
    const regen = document.getElementById("regen-btn");
    if (regen) regen.onclick = () => runGeneration();

    document.getElementById("discard-btn").onclick = () => {
      g.tasks = null;
      g.selected = new Set();
      g.change = "";
      renderGenerator();
    };

    const changeForm = document.getElementById("change-form");
    changeForm.change.addEventListener("input", () => {
      g.change = changeForm.change.value;
    });
    changeForm.addEventListener("submit", (event) => {
      event.preventDefault();
      const change = changeForm.change.value.trim();
      if (!change) {
        changeForm.change.focus();
        return;
      }
      const previousPlan = g.tasks.map((t) => ({
        id: null, title: t.title, date: t.date, start: t.start, end: t.end, note: t.note || "", done: false
      }));
      runGeneration({ previousPlan, change });
    });

    const picked = () => pickedTasks(g);

    const replaceClashing = document.getElementById("replace-clashing-btn");
    if (replaceClashing) {
      replaceClashing.onclick = () => {
        const chosen = picked();
        const clashing = clashingTasks(chosen);
        armConfirm(replaceClashing, `Usunąć ${clashing.length} ${plural(clashing.length, "kolidujące", "kolidujące", "kolidujących")}?`, async () => {
          setBusy(replaceClashing, true, "Zapisywanie…");
          const removed = new Set(clashing.map((t) => t.id));
          const kept = state.tasks.filter((t) => !removed.has(t.id));
          const ok = await updateTasks([...kept, ...chosen],
            `Dodano ${chosen.length} ${plural(chosen.length, "zadanie", "zadania", "zadań")}, usunięto ${clashing.length} ${plural(clashing.length, "kolidujące", "kolidujące", "kolidujących")}.`);
          if (ok) finishGeneration(chosen);
          else setBusy(replaceClashing, false);
        });
      };
    }

    const accept = document.getElementById("accept-btn");
    if (accept) {
      accept.onclick = async () => {
        setBusy(accept, true, "Dodawanie…");
        const chosen = picked();
        const ok = await updateTasks([...state.tasks, ...chosen], `Dodano ${chosen.length} ${plural(chosen.length, "zadanie", "zadania", "zadań")} do kalendarza.`);
        if (ok) finishGeneration(chosen);
        else setBusy(accept, false);
      };
    }
    const replace = document.getElementById("replace-btn");
    if (replace) {
      replace.onclick = () =>
        armConfirm(replace, "Usunąć obecne zadania?", async () => {
          setBusy(replace, true, "Zapisywanie…");
          const chosen = picked();
          const ok = await updateTasks(chosen, "Kalendarz zastąpiony nowym planem.");
          if (ok) finishGeneration(chosen);
          else setBusy(replace, false);
        });
    }
  }

  function finishGeneration(chosen) {
    const g = state.generator;
    g.tasks = null;
    g.questions = null;
    g.selected = new Set();
    g.prompt = "";
    g.clarification = "";
    g.change = "";
    g.pending = {};
    const first = sortTasks(chosen)[0];
    if (first) state.weekStart = startOfWeek(parseISODate(first.date));
    location.hash = "#/kalendarz";
  }

  // Zaznaczone zadania z podglądu, gotowe do zapisu (bez id: serwer nada nowe).
  function pickedTasks(g) {
    return (g.tasks || [])
      .filter((_, i) => g.selected.has(i))
      .map((t) => ({ id: null, title: t.title, date: t.date, start: t.start, end: t.end, note: t.note || "", done: false }));
  }

  function overlaps(a, b) {
    return a.date === b.date && toMinutes(a.start) < toMinutes(b.end) && toMinutes(b.start) < toMinutes(a.end);
  }

  // Istniejące zadania z kalendarza, które nakładają się na nowe.
  function clashingTasks(newTasks) {
    return state.tasks.filter((t) => newTasks.some((n) => overlaps(t, n)));
  }

  // Zajęte terminy od dziś, przekazywane do AI, żeby planowało w wolnym czasie.
  function busySlots() {
    const todayIso = toISODate(new Date());
    return sortTasks(state.tasks.filter((t) => t.date >= todayIso))
      .slice(0, 100)
      .map((t) => ({ title: t.title, date: t.date, start: t.start, end: t.end }));
  }

  function cancelGeneration() {
    const g = state.generator;
    const controller = g.controller;
    g.controller = null;
    if (controller) controller.abort();
    const wasEditing = Boolean(g.pending.previousPlan);
    g.loading = false;
    g.questions = null;
    g.clarification = "";
    g.error = "";
    g.pending = {};
    if (!wasEditing) g.tasks = null; // przy poprawianiu wracamy do poprzedniego planu
    toast("Anulowano.");
    renderGenerator();
  }

  // extra: { previousPlan, change } przy poprawianiu gotowego planu.
  async function runGeneration(extra = {}) {
    const g = state.generator;
    if (g.controller) g.controller.abort();
    const controller = new AbortController();
    g.controller = controller;
    g.pending = extra;
    g.loading = true;
    g.error = "";
    g.questions = null;
    renderGenerator();
    try {
      // Plan sprawdzamy na tle aktualnego kalendarza.
      await loadTasks();
      const result = await api.generatePlan(g.prompt, g.clarification, { ...extra, busy: busySlots() }, controller.signal);
      if (g.controller !== controller) return; // anulowane albo zastąpione nowym zapytaniem
      if (result.status === "ok") {
        g.tasks = Array.isArray(result.tasks) ? result.tasks : [];
        g.selected = new Set(g.tasks.map((_, i) => i));
        if (extra.change) {
          g.change = "";
          toast("Plan poprawiony.", "success");
        }
        g.pending = {};
      } else if (result.status === "clarify") {
        g.questions = Array.isArray(result.questions) && result.questions.length ? result.questions : ["Doprecyzuj, proszę, swój plan."];
      } else {
        g.error = result.message || "Nie udało się wygenerować planu.";
        g.pending = {};
        if (!extra.previousPlan) g.tasks = null;
      }
    } catch (error) {
      if (g.controller !== controller) return;
      g.error = error.message;
      g.pending = {};
      if (!extra.previousPlan) g.tasks = null;
    } finally {
      if (g.controller === controller) {
        g.controller = null;
        g.loading = false;
        if (currentRoute() === "generator") renderGenerator();
      }
    }
  }

  // ---------- Historia ----------

  // ---------- Ustawienia ----------

  const KEY_SOURCES = {
    settings: "zapisany w Ustawieniach",
    environment: "z pliku .env (zmienna OPENROUTER_API_KEY)",
    "built-in": "wbudowany w aplikację"
  };

  async function showSettings() {
    renderLoading("Wczytywanie ustawień…");
    try {
      const settings = await api.getSettings();
      if (currentRoute() === "ustawienia") renderSettings(settings);
    } catch (error) {
      if (api.session.token) renderFailure(error.message, showSettings);
    }
  }

  function renderSettings(st) {
    const status = st.aiKeyConfigured
      ? `<p class="status status--ok">Klucz jest ustawiony: <code>${esc(st.aiKeyPreview)}</code> — ${esc(KEY_SOURCES[st.aiKeySource] || st.aiKeySource)}.</p>`
      : `<p class="status status--missing">Brak klucza. Generator AI nie będzie działał, reszta aplikacji tak.</p>`;

    app.innerHTML = `
      <section class="page page--narrow">
        <div class="page-head">
          <div>
            <h1>Ustawienia</h1>
            <p class="muted">${st.desktop ? "Ustawienia tej aplikacji na tym komputerze." : "Backend uruchomiony w trybie deweloperskim."}</p>
          </div>
        </div>

        <div class="card stack">
          <h2>Generator AI — klucz OpenRouter</h2>
          ${status}
          ${st.desktop ? `
            <form class="stack" id="key-form" autocomplete="off">
              <label class="field">
                <span>${st.aiKeyConfigured ? "Zamień na inny klucz" : "Wklej klucz OpenRouter"}</span>
                <input type="password" name="key" placeholder="sk-or-v1-…" maxlength="300" spellcheck="false" />
                <small class="muted">Klucz utworzysz na openrouter.ai → Keys → Create Key. Zostaje tylko na tym komputerze.</small>
              </label>
              <p class="form-error hidden" id="key-error"></p>
              <div class="row row--wrap row--end">
                ${st.aiKeySource === "settings" ? `<button type="button" class="btn btn--danger-ghost" id="key-remove">Usuń zapisany klucz</button>` : ""}
                <button type="submit" class="btn btn--primary" id="key-save">Zapisz klucz</button>
              </div>
            </form>` : `
            <p class="muted">Klucz ustawia się w pliku <code>.env</code> (OPENROUTER_API_KEY); po zmianie uruchom backend ponownie.</p>`}
        </div>

        ${st.desktop ? `
          <div class="card stack">
            <h2>Aplikacja</h2>
            <p class="muted">SmartPlan AI działa w tle i jest otwarty w przeglądarce. Zamknięcie karty nie wyłącza aplikacji — użyj przycisku poniżej. Twoje dane zostają na tym komputerze.</p>
            <div class="row row--end">
              <button type="button" class="btn btn--ghost" id="app-shutdown">Zamknij aplikację</button>
            </div>
          </div>` : ""}
      </section>`;

    const form = document.getElementById("key-form");
    if (form) {
      const errorEl = document.getElementById("key-error");
      form.addEventListener("submit", async (event) => {
        event.preventDefault();
        const key = form.key.value.trim();
        if (!key) {
          form.key.focus();
          return;
        }
        const button = document.getElementById("key-save");
        setBusy(button, true, "Zapisywanie…");
        errorEl.classList.add("hidden");
        try {
          const updated = await api.saveAiKey(key);
          toast("Klucz zapisany.", "success");
          renderSettings(updated);
        } catch (error) {
          errorEl.textContent = error.message;
          errorEl.classList.remove("hidden");
          setBusy(button, false);
        }
      });
      const remove = document.getElementById("key-remove");
      if (remove) {
        remove.addEventListener("click", () =>
          armConfirm(remove, "Na pewno usunąć?", async () => {
            try {
              const updated = await api.removeAiKey();
              toast("Zapisany klucz usunięty.", "success");
              renderSettings(updated);
            } catch (error) {
              toast(error.message, "error");
            }
          })
        );
      }
    }

    const shutdown = document.getElementById("app-shutdown");
    if (shutdown) {
      shutdown.addEventListener("click", () =>
        armConfirm(shutdown, "Na pewno zamknąć?", async () => {
          setBusy(shutdown, true, "Zamykanie…");
          try {
            await api.shutdownApp();
            document.getElementById("topbar").classList.add("hidden");
            app.innerHTML = `
              <section class="page page--narrow">
                <div class="empty-state">
                  <h2>Aplikacja została zamknięta</h2>
                  <p>Możesz zamknąć tę kartę. Aby wrócić, uruchom SmartPlan AI ponownie.</p>
                </div>
              </section>`;
          } catch (error) {
            toast(error.message, "error");
            setBusy(shutdown, false);
          }
        })
      );
    }
  }

  async function showHistory() {
    renderLoading("Wczytywanie historii…");
    try {
      await Promise.all([loadTasks(), api.getHistory().then((h) => (state.history = h))]);
    } catch (error) {
      if (api.session.token) renderFailure(error.message, showHistory);
      return;
    }
    if (currentRoute() === "historia") renderHistory();
  }

  function renderHistory() {
    const plans = state.history || [];
    const total = state.tasks.length;
    const done = state.tasks.filter((t) => t.done).length;
    const defaultTitle = `Plan z ${new Intl.DateTimeFormat("pl-PL").format(new Date())}`;

    app.innerHTML = `
      <section class="page page--narrow">
        <div class="page-head">
          <div>
            <h1>Historia planów</h1>
            <p class="muted">Zapisuj migawki kalendarza, żeby śledzić postępy i wracać do dobrych planów.</p>
          </div>
        </div>

        <form class="card stack" id="archive-form">
          <h2>Zarchiwizuj bieżący plan</h2>
          <p class="muted">W kalendarzu: <strong>${total}</strong> ${plural(total, "zadanie", "zadania", "zadań")}, wykonane: <strong>${done}</strong>.</p>
          <div class="row row--wrap">
            <label class="field field--grow">
              <span>Nazwa</span>
              <input type="text" name="title" maxlength="200" value="${esc(defaultTitle)}" required />
            </label>
            <button type="submit" class="btn btn--primary" id="archive-btn" ${total ? "" : "disabled"}>Archiwizuj</button>
          </div>
          ${total ? "" : `<p class="muted small">Kalendarz jest pusty — nie ma czego archiwizować.</p>`}
        </form>

        <div class="history">
          ${plans.length === 0 ? `<p class="hint">Nie masz jeszcze zarchiwizowanych planów.</p>` : plans.map(renderPlan).join("")}
        </div>
      </section>`;

    const form = document.getElementById("archive-form");
    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      const title = form.title.value.trim();
      if (!title) {
        form.title.focus();
        return;
      }
      const button = document.getElementById("archive-btn");
      setBusy(button, true, "Zapisywanie…");
      try {
        const saved = await api.archivePlan(title);
        state.history = [saved, ...(state.history || [])];
        toast("Plan zapisany w historii.", "success");
        renderHistory();
      } catch (error) {
        toast(error.message, "error");
        setBusy(button, false);
      }
    });

    app.querySelectorAll("[data-restore]").forEach((btn) => {
      btn.addEventListener("click", () =>
        armConfirm(btn, "Zastąpić obecny kalendarz?", async () => {
          const plan = plans.find((p) => String(p.id) === btn.dataset.restore);
          if (!plan || !Array.isArray(plan.tasks)) return;
          setBusy(btn, true, "Przywracanie…");
          const restored = plan.tasks.map((t) => ({ ...t, id: null }));
          const ok = await updateTasks(restored, "Plan przywrócony do kalendarza.");
          if (ok) {
            const first = sortTasks(restored)[0];
            if (first) state.weekStart = startOfWeek(parseISODate(first.date));
            location.hash = "#/kalendarz";
          } else {
            setBusy(btn, false);
          }
        })
      );
    });

    app.querySelectorAll("[data-delete-plan]").forEach((btn) => {
      btn.addEventListener("click", () =>
        armConfirm(btn, "Na pewno usunąć?", async () => {
          setBusy(btn, true, "Usuwanie…");
          try {
            await api.deletePlan(btn.dataset.deletePlan);
            state.history = (state.history || []).filter((p) => String(p.id) !== btn.dataset.deletePlan);
            toast("Plan usunięty z historii.", "success");
            renderHistory();
          } catch (error) {
            toast(error.message, "error");
            setBusy(btn, false);
          }
        })
      );
    });
  }

  function renderPlan(plan) {
    const totalCount = plan.tasksCount || 0;
    const doneCount = plan.completedCount || 0;
    const percent = totalCount ? Math.round((doneCount / totalCount) * 100) : 0;
    const tasks = Array.isArray(plan.tasks) ? sortTasks(plan.tasks) : [];
    return `
      <article class="card plan">
        <div class="row row--wrap">
          <div>
            <h3>${esc(plan.title)}</h3>
            <p class="muted small">${esc(formatTimestamp(plan.createdAt))}</p>
          </div>
          <span class="spacer"></span>
          <div class="plan__score">
            <strong>${doneCount}/${totalCount}</strong>
            <span class="muted small">wykonanych</span>
          </div>
        </div>
        <div class="progress"><span style="width:${percent}%"></span></div>
        ${tasks.length ? `
          <details class="plan__details">
            <summary>Pokaż zadania (${tasks.length})</summary>
            <ul class="plan__tasks">
              ${tasks
                .map(
                  (t) => `<li class="${t.done ? "is-done" : ""}">
                    <span class="task__time">${esc(fmtDayMonth.format(parseISODate(t.date)))}, ${esc(t.start)}–${esc(t.end)}</span>
                    <span>${esc(t.title)}</span>
                  </li>`
                )
                .join("")}
            </ul>
          </details>` : plan.sampleTasks && plan.sampleTasks.length ? `
          <div class="chips">${plan.sampleTasks.map((s) => `<span class="chip chip--static">${esc(s)}</span>`).join("")}</div>` : ""}
        <div class="row">
          <span class="spacer"></span>
          <button type="button" class="btn btn--danger-ghost btn--small" data-delete-plan="${esc(plan.id)}">Usuń</button>
          ${tasks.length ? `<button type="button" class="btn btn--ghost btn--small" data-restore="${esc(plan.id)}">Przywróć do kalendarza</button>` : ""}
        </div>
      </article>`;
  }

  // ---------- Start ----------

  document.getElementById("logout-btn").addEventListener("click", () => {
    api.logout();
    resetUserState();
    location.hash = "#/logowanie";
  });

  window.addEventListener("spai:unauthorized", () => {
    resetUserState();
    if (modal.open) modal.close();
    toast("Sesja wygasła. Zaloguj się ponownie.", "error");
    location.hash = "#/logowanie";
    render();
  });

  window.addEventListener("hashchange", render);
  render();
})();
