# Контур сроков — backend

Модульный монолит для мониторинга строительных работ и прогнозирования отклонений сроков.

## Стек

- Java 25, Spring Boot 4.2.
- Spring Security и собственный JWT (access token, 2 часа).
- PostgreSQL 17 и Liquibase.
- React + TypeScript на frontend.
- Spring Cloud OpenFeign для внешнего DeepSeek API; числовой прогноз всегда рассчитывает backend.

## Модули

- identity — регистрация, вход, профиль и JWT.
- construction — проекты, участники и проектные роли, отделы, работы, зависимости, сменные отчёты, задачи обеспечения, приёмка, прогноз рисков и журнал решений.
- shared — общая инфраструктура, включая Clock.

Межмодульные вызовы проходят через публичные API и события; REST/Feign между внутренними модулями не используется. Application services зависят от inbound/outbound ports, Spring Data адаптеры реализуют output ports. Подробности и транзакционные гарантии описаны в [docs/architecture.md](docs/architecture.md). Доступ к проекту проверяется по членству и проектной роли; @PreAuthorize расположен в контроллерах. В сервисах остаётся бизнес-валидация назначений: бригадир может отчитываться только по назначенной работе, сотрудник отдела — по своей задаче/отделу.

## Что намеренно не используется

- Интеграция с почтой и SMTP — не подключена. Смена email в аккаунте остаётся обычной операцией API без отправки писем.
- Redis — не нужен для текущего MVP.
- MinIO / S3 — не разворачивается.
- Kafka и Keycloak — не используются.

В Compose только PostgreSQL и backend. Фотоотчёты и объектное хранилище не входят в этот этап; их можно добавить отдельно, когда появится необходимость.

## Прогнозирование

Backend рассчитывает оставшийся объём, средний фактический темп по сменным отчётам, требуемый темп, рабочие дни, зависимости, резерв и ожидаемую готовность задач отделов. Календарь MVP учитывает рабочие дни с понедельника по пятницу; официальные праздничные дни и индивидуальные графики смен пока не настроены.

Уровни LOW / MEDIUM / HIGH / CRITICAL — это результат правил, а не статистическая вероятность. Если нет достаточного количества фактических отчётов, возвращается INSUFFICIENT_DATA.

AI получает обезличенный JSON-контекст: код и название работы, даты, объём, темп, причины простоев и связанные работы. Имена, email и пользовательские ID в DeepSeek не отправляются. AI формулирует причины и варианты действий, но не пересчитывает прогноз и не меняет график. Ответ запрашивается в JSON-режиме и проверяется JSON Schema. При ошибке провайдера API продолжает работать с детерминированным объяснением.

## Профили

### local (по умолчанию)

- AI провайдер — локальная заглушка, никаких внешних запросов к DeepSeek.
- На первом запуске создаётся демонстрационный проект «ЖК Северный» с отделами, работами, зависимостями, задачами обеспечения и сменными отчётами.
- Demo-пользователи создаются только в профиле local.

Учётные данные:
- manager@time-contour.local
- foreman@time-contour.local
- brigadier@time-contour.local
- design@time-contour.local
- supply@time-contour.local
- finance@time-contour.local

Пароль для всех: DemoPassword!2026.

### prod

Используется реальный DeepSeek API. Перед запуском задайте переменные окружения:

- SPRING_PROFILES_ACTIVE=prod
- DEEPSEEK_API_KEY — ключ DeepSeek.
- DEEPSEEK_MODEL=deepseek-flash (можно переопределить).
- DEEPSEEK_BASE_URL=https://api.deepseek.com.
- Сильный JWT_SECRET, DB_PASSWORD и корректный FRONTEND_ORIGINS.

Не кладите ключ в репозиторий и не добавляйте его в Docker image. Файл с ключом, лежащий рядом с проектом, автоматически не читается — Compose передаёт только переменные окружения.

Реальный smoke-test провайдера можно запустить локально из PowerShell в папке backend:

~~~powershell
$env:DEEPSEEK_API_KEY = (Get-Content '..\time-contour-api-key-deepseek-flush.txt' -Raw).Trim()
$env:DEEPSEEK_BASE_URL = 'https://api.deepseek.com'
$env:DEEPSEEK_MODEL = 'deepseek-flash'
.\mvnw.cmd -Dtest=DeepSeekIntegrationTest test
~~~

Тест отправляет обезличенный тестовый JSON в DeepSeek и проверяет, что ответ соответствует JSON Schema. Для запуска через GitHub Actions добавьте ключ в Repository Settings → Secrets and variables → Actions → New repository secret с именем DEEPSEEK_API_KEY и вручную запустите Backend CI (workflow_dispatch). Без ключа smoke-test пропускается.

## Запуск локально

~~~bash
docker compose up -d --build
~~~

По умолчанию Compose использует профиль local. API: http://localhost:8080. PostgreSQL доступен на localhost:5432. Отдельные сервисы Redis/MinIO не нужны.

Проверка:

~~~bash
mvn clean test
~~~

## API MVP

- GET /api/v1/projects
- GET /api/v1/projects/{projectId}/overview
- GET /api/v1/projects/{projectId}/departments
- GET /api/v1/projects/{projectId}/works
- POST /api/v1/projects/{projectId}/works
- GET /api/v1/projects/{projectId}/works/{workId}
- POST /api/v1/projects/{projectId}/works/{workId}/reports
- POST /api/v1/projects/{projectId}/works/{workId}/submit-review
- POST /api/v1/projects/{projectId}/works/{workId}/accept
- POST /api/v1/projects/{projectId}/works/{workId}/return
- GET /api/v1/projects/{projectId}/department-tasks
- POST /api/v1/projects/{projectId}/department-tasks
- PATCH /api/v1/projects/{projectId}/department-tasks/{taskId}
- GET /api/v1/projects/{projectId}/risks
- POST /api/v1/projects/{projectId}/risks/{workId}/analysis
- POST /api/v1/projects/{projectId}/risks/{workId}/decisions
- GET /api/v1/projects/{projectId}/reports

Изменения статусов, отчёты и решения записываются в журнал аудита.
