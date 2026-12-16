# SPAI — SmartPlan AI

First study project with Artemsy and Mishas

Календарь задач с генерацией планов через ИИ. Интерфейс на польском.

```
frontend/   HTML/CSS/JS без сборки: логин, календарь, генератор ИИ, история, настройки
backend/    Java 21 + Spring Boot: API и раздача фронта на http://localhost:8080
db/         схема PostgreSQL и миграции (Flyway берёт их отсюда)
docs/       описание API и отчёт о тестах
```

## Приложение (открыл — работает)

Готовые сборки лежат на странице **Releases** репозитория:

- **macOS** (Apple Silicon): `SmartPlan-AI-macOS.dmg` — открыть, перетащить «SmartPlan AI» в «Программы».
  При первом запуске macOS ругнётся на неизвестного разработчика: правый клик по приложению → «Открыть» → «Открыть».
- **Windows**: `SmartPlan-AI-Windows.zip` — распаковать и запустить `SmartPlan AI.exe`.
  Если SmartScreen предупредит: «Подробнее» → «Выполнить в любом случае».

Java ставить не нужно, она внутри. При запуске само откроется окно браузера с приложением.
Данные (база, настройки, логи) лежат в папке `.smartplan` в домашней папке пользователя.
Закрытие вкладки приложение не выключает: Ustawienia → «Zamknij aplikację».
Повторный запуск, пока приложение работает, просто откроет его в браузере.

Ключ OpenRouter вшивается при сборке из GitHub Secrets (`OPENROUTER_API_KEY`).
Если его отзовут или кончится лимит, новый ключ вставляется в приложении: вкладка «Ustawienia».

### Как выпустить новую версию

1. Один раз: Settings → Secrets and variables → Actions → New repository secret →
   имя `OPENROUTER_API_KEY`, значение — ключ.
2. Releases → «Draft a new release» → тег, например `v1.0.0` → «Publish release».
3. Через 5–10 минут GitHub Actions («Aplikacja desktop») приложит к релизу `.dmg` и `.zip`.

Собрать у себя без GitHub (нужен JDK 21+ с `jpackage`, ключ берётся из `.env`):
- macOS / Linux: `cd backend && ./build-desktop.sh` → `backend/target/desktop/`
- Windows: `cd backend; .\build-desktop.ps1` → `backend\target\desktop\`

## Запуск для разработки (локальная база H2)

Нужна Java 21. Maven ставить не нужно.

1. Скопируй `.env.example` в `.env` и вставь ключ OpenRouter в `OPENROUTER_API_KEY`.
   Без ключа всё работает, кроме генератора ИИ.
2. Запусти бэкенд:
   - macOS / Linux: `cd backend && ./run-local.sh`
   - Windows: `cd backend`, затем `.\mvnw.cmd '-Dmaven.test.skip=true' package` и `.\run-local.cmd`
3. Открой http://localhost:8080 — бэкенд сам отдаёт фронт, отдельно ничего запускать не нужно.

После правок во `frontend/` перезапусти бэкенд (фронт копируется при сборке).
Для быстрой правки фронта без перезапуска можно открыть `frontend/index.html` напрямую или через
`python3 -m http.server 5500` в папке `frontend` — тогда он ходит в API на `127.0.0.1:8080`.

## Запуск с PostgreSQL

1. В `.env` задай `DB_PASSWORD`.
2. `docker compose up -d` — поднимет PostgreSQL 17.
3. Запусти бэкенд с профилем `postgres`:
   - macOS / Linux: `cd backend && ./run-local.sh --postgres`
   - Windows: `.\run-local.cmd -Postgres`

Таблицы создаёт Flyway из `db/migrations` при первом старте. Если `V1` уже
накатывали вручную по инструкции из `db/README.md`, Flyway это учтёт и пропустит её.
Новые изменения схемы добавляй новым файлом `db/migrations/V2__opisanie.sql`,
уже применённые миграции не меняй.

## Тесты

```bash
cd backend
./mvnw test          # Windows: .\mvnw.cmd test
```

API описано в [docs/api.md](docs/api.md).
