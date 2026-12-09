# SPAI — SmartPlan AI

First study project with Artemsy and Mishas

Календарь задач с генерацией планов через ИИ. Интерфейс на польском.

```
frontend/   HTML/CSS/JS без сборки: логин, календарь, генератор ИИ, история
backend/    Java 21 + Spring Boot (API на http://127.0.0.1:8080)
db/         схема PostgreSQL и миграции (Flyway берёт их отсюда)
docs/       описание API и отчёт о тестах
```

## Быстрый запуск (локальная база H2)

Нужна Java 21. Maven ставить не нужно.

1. Скопируй `.env.example` в `.env` и вставь ключ OpenRouter в `OPENROUTER_API_KEY`.
   Без ключа всё работает, кроме генератора ИИ.
2. Запусти бэкенд:
   - macOS / Linux: `cd backend && ./run-local.sh`
   - Windows: `cd backend`, затем `.\mvnw.cmd '-Dmaven.test.skip=true' package` и `.\run-local.cmd`
3. Открой `frontend/index.html` в браузере (двойным кликом) и зарегистрируйся.

Если браузер не пускает запросы с файла, запусти простой сервер и открой
http://localhost:5500:

```bash
cd frontend
python3 -m http.server 5500
```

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
