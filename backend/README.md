# SmartPlan AI backend

Первый этап: Java 21, Maven Wrapper, Spring Boot 4.1.2, Spring Web, Security,
Validation, JPA и драйвер PostgreSQL. Maven отдельно устанавливать не нужно.
Spring Initializr сейчас предлагает стабильную ветку 4.x вместо 3.x.

## Первый запуск (PowerShell)

После установки Java полностью перезапустите VS Code, затем:

```powershell
cd 'C:\Users\zhyol\Desktop\Git Katerina\SPAI\backend'
java -version
.\mvnw.cmd verify
.\mvnw.cmd spring-boot:run
```

При первом запуске Maven скачает зависимости из интернета.
В другом терминале:

```powershell
Invoke-RestMethod http://127.0.0.1:8080/api/health
```

Ответ: `{"status":"UP","service":"SmartPlan AI backend"}`.
Остановка сервера: Ctrl+C. По умолчанию сервер доступен только на этом компьютере.

## Профили базы данных

По умолчанию используется профиль `local` с файловой базой H2:
`backend/data/smartplan.mv.db`. Задачи, аккаунты и архив планов сохраняются после
остановки приложения. Запускай локальный backend командой `.\run-local.ps1`.
Если PowerShell блокирует сценарии, запускай `.\run-local.cmd` — он временно
разрешает выполнение только для собственного процесса PowerShell и не меняет
системную политику.
При первом запуске скрипт создаёт JWT-секрет и хранит его зашифрованным для текущей
учётной записи Windows в `backend/.local-secrets/`. Ключ OpenRouter можно указать в
корневом `.env` рядом с `.env.example`; скрипт прочитает его, поскольку Spring сам
`.env` не загружает. `.env` исключён из Git, но хранит значение обычным текстом на
диске. Если ключ не указан, скрипт попросит ввести его скрыто и сохранит
зашифрованным; Enter запустит backend без генерации ИИ.
Проверка `/api/health` подтверждает работу HTTP-сервера, а не готовность PostgreSQL.

Для PostgreSQL: задай `DB_PASSWORD` в корневом `.env`, выполни `docker compose up -d`
в корне репозитория и запусти `.\run-local.cmd -Postgres` (Windows) или
`./run-local.sh --postgres` (macOS/Linux). Схему создаёт Flyway из `db/migrations`;
Hibernate в профиле `postgres` таблицы не трогает.

На macOS/Linux локальный запуск с H2: `./run-local.sh` (JWT-секрет создаётся в
`backend/.local-secrets/jwt-secret`, ключ OpenRouter берётся из корневого `.env`).

## Что дальше

Реализованы регистрация и вход с JWT, личные календарные задачи, генерация плана
через OpenRouter, архив планов (с полной копией задач) и удаление планов из архива.
Сущности JPA соответствуют схеме `db/migrations/V1__initial_schema.sql`
(`users`, `tasks`, `plans`, `plan_tasks`). API описан в `docs/api.md`.
