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

Для уже созданной базы PostgreSQL задайте параметры в текущем терминале:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'postgres'
$env:DB_URL = 'jdbc:postgresql://localhost:5432/smartplan'
$env:DB_USER = 'smartplan'
# Установите DB_PASSWORD в окружении перед запуском; не сохраняйте пароль в Git.
.\mvnw.cmd spring-boot:run
```

Приложение не загружает корневой `.env` автоматически. PostgreSQL пока не настроен
и подключение к нему не проверено. Перед созданием постоянных таблиц нужно добавить
миграции; профиль `postgres` использует `ddl-auto=validate`.

## Что дальше

В локальном профиле реализованы регистрация и вход с JWT, личные календарные задачи,
генерация плана через OpenRouter и архив планов на аккаунт. API описан в
`docs/api.md`. Перед публикацией нужно подготовить и проверить миграции PostgreSQL,
настроить секреты и провести пользовательское тестирование.
