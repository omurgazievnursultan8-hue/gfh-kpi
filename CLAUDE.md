# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repository state

Spec-only. No source code yet — only the technical spec for the ГФХ Employee Evaluation System ("Система оценки эффективности сотрудников ОАО ГФХ"). All `.md` files live in `docs/initial/`. First implementation work starts from these specs.

No build/lint/test commands exist yet. When code is added, the spec mandates:
- Backend: Spring Boot (Java), REST, Liquibase migrations, Maven/Gradle build, JUnit + Testcontainers (PostgreSQL) for integration tests.
- Frontend: React + Vite, `npm install` / `npm run build`, Redux Toolkit, React Router v6, Tailwind + shadcn/ui, Recharts, react-i18next.
- Deploy: Docker Compose (`nginx`, `spring-boot`, `postgres`), NGINX reverse proxy + SSL.

## Spec documents

Read in this order. Every module spec is **not self-contained** — always load `GFH_Part1_General.md` alongside it.

| File | Content |
|---|---|
| `GFH_Part1_General.md` | System overview §1–14: hierarchy, roles, criteria, rating formulas, periods, workflow, security, `system_settings` |
| `GFH_Module1_Auth_v2.md` | Roles, org structure, JWT auth, delegations, `resolveEvaluator` |
| `GFH_Module2_Criteria_v2.md` | Criteria, anti-bonuses, weight validation, rating engine |
| `GFH_Module3_Workflow_v2.md` | Evaluation lifecycle, appeals, notifications, Quartz scheduler, files |
| `GFH_Module4_Analytics_v2.md` | Dashboards, hierarchical analytics, report export |
| `GFH_Module5_Audit_v2.md` | Audit log, i18n (ru/kg), admin panel, on-premise ops |
| `GFH_Pages_v1.md` | All 33 sidebar pages + 45 modals: route/roles/components/API/states/mobile |

Module dependency chain: **M1 → M2 → M3 → M4 → M5** (each requires all prior modules implemented).

## Architecture (from spec)

**Domain.** Periodic employee evaluation with hierarchical rating rollup. Org tree: Организация → Блоки → Департаменты → Отделы → Сотрудники. Roles (enum): `ADMIN`, `CHAIRMAN`, `BLOCK_HEAD`, `DEPARTMENT_HEAD`, `UNIT_HEAD`, `EMPLOYEE`.

**Rating engine** is the core. Each criterion has `scope` (GLOBAL/BLOCK/DEPARTMENT/UNIT/INDIVIDUAL) inherited down the tree, a `weight`, and `is_penalty` flag (anti-bonus). Positive criteria weights for any employee must sum to exactly 100%; anti-bonuses sit on top. Manager rating blends own rating (W1) + average of direct subordinates (W2). Ratings cascade bottom-up via topological sort (`RatingService.calculateAllRatings`) and recalc in real time after each score.

**`resolveEvaluator(userId, periodId)`** (Part1 §3.4) decides who scores whom: checks active delegation chain first, walks up the hierarchy past deactivated managers, marks `UNEVALUABLE` when no evaluator and no subordinates exist.

**Workflow** (Part1 §6): scheduler opens period → evaluator scores → system computes rating → employee reacts AGREE/DISAGREE → appeals reviewed one level up (`UPHELD`/`OVERTURNED`, final) → period `CLOSED`, ratings recalculated. Missed deadlines trigger automatic anti-bonuses (`is_system=true`, score=100).

**Audit** is append-only; a PostgreSQL trigger blocks UPDATE/DELETE on `audit_log`. Writes happen via Spring AOP on service methods.

## Known spec conflicts — resolve before coding

`GFH_Part1_General.md` is **v3.0**; all modules are **v4.0**. Where they disagree, **modules win**. Part1 is stale on:

1. **Role enum** — Part1 `DEPUTY_CHAIRMAN`/`HEAD_OF_DEPARTMENT`/`HEAD_OF_DEPARTMENT_UNIT` vs module `BLOCK_HEAD`/`DEPARTMENT_HEAD`/`UNIT_HEAD`. Use module names.
2. **Notifications** — Part1 says Email + In-app; M3 says **in-app only** (WebSocket/STOMP). Use M3.
3. **`final_rating`** — Part1 allows negative; M2 enforces `MAX(0, ...)`. Use M2.
4. **JWT storage** — Part1 says `Authorization` header; M1 says `httpOnly` cookie + CSRF Double Submit. Use M1.
5. **`system_settings` keys** — manager weight + auto-anti-bonus keys are named differently in Part1 vs M2. Use M2 names.
6. **API prefix** — all endpoints are `/api/v1/...` (Part1 omits `v1`).
7. **Backup schedule** — Part1 §13.1 vs M5 differ on times/retention. Use M5.

Missing referenced files: `GFH_UI_Sidebar_v2.md`, `GFH_UI_Sidebar_Items.md` (cited by `GFH_Pages_v1.md` for routes/sidebar) — not in repo.

## Conventions mandated by spec

- API error format everywhere: `{ code, message_ru, message_kg, details }`.
- All list endpoints: offset pagination `?page=0&size=20`, response `{ content, totalElements, totalPages, number, size }`.
- Bilingual DB columns: `name_ru`/`name_kg`, `description_ru`/`description_kg`, `title_ru`/`title_kg`, `body_ru`/`body_kg`. Default UI language: Russian; ru/kg toggle without reload.
- Optimistic locking (`@Version`) on `users`, `org_units`, `evaluations`, `evaluation_scores`.
- Timezone `Asia/Bishkek` for all scheduling/deadlines; working days computed against `production_calendar`.
- Frontend feature-based folders: `src/features/auth/`, `src/features/users/`, etc.
- Analytics view state persisted in `localStorage`; evaluation form drafts autosaved to `localStorage` every 30s.
