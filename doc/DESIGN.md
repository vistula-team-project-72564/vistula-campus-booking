# Design Document: Vistula Campus Room & Equipment Booking Portal

Course: **Team Project - IT** (Vistula University - Shared Semester Project, targeting grades 4.0 - 5.0)
Authors: **Student `74378`** (`vistula-team-project-74378`) & **Student `72564`** (`vistula-team-project-72564`)

## 1. Understanding Summary
- **Product:** A full-stack **Campus Room & Equipment Booking Portal** built with Java 21, Spring Boot 3.5, Flyway, PostgreSQL, and a vanilla HTML/CSS/JS frontend.
- **Users:** Students (browse availability, book non-overlapping room + equipment slots, cancel own bookings) and Campus Staff/Admins (manage rooms/equipment, approve/reject bookings, review utilization SQL reports), plus 1-click Demo Login accounts for lecturer assessment.
- **Hard Constraints:** Brand-new GitHub repository (`vistula-campus-booking`), public Render Docker + Supabase PostgreSQL deployment staying active through the winter examination session, zero committed secrets, Pull Request collaboration between `74378` and `72564`, and clean readable code suitable for an individual no-AI practical/oral defence.
- **Non-Goals:** Email/SMS notifications, payments, external AI/LLM APIs, or changes to earlier assignment repositories.

## 2. Non-Functional Assumptions
- **Performance:** Sub-200ms warm API responses; `hikari.maximum-pool-size=5` sized for Supabase Session Pooler; `-Xmx256m` JVM cap inside Render's 512 MB free tier.
- **Scale:** Campus demo workload (tens of rooms/equipment items, hundreds of bookings, ~10-50 concurrent users).
- **Security:** `BCryptPasswordEncoder` password hashes, stateless `HS256` JWT Bearer tokens, Spring Security RBAC (`STUDENT`, `ADMIN`), synthetic demo accounts only.
- **Reliability:** Transactional double-booking guard (`@Transactional` overlap query before insert/status change), Flyway versioned migrations (`V1` schema + `V2` seed) verified by `spring.jpa.hibernate.ddl-auto=validate`.

## 3. Decision Log
| Decision | Options Considered | Choice & Rationale |
| :--- | :--- | :--- |
| Architecture | (1) Single Spring Boot + static UI, (2) Spring Boot + React on GH Pages, (3) Thymeleaf | **Option 1**: Zero CORS/multi-host drift, 1 Render container, clean REST contract + Swagger UI, easy to modify live in oral defence. |
| Database | (1) Render Free Postgres, (2) Supabase Postgres via Session Pooler | **Option 2**: Avoids Render's 30-day DB expiry (`Jan 24, 2027`) so data remains online through winter exams; `cb_` table prefix prevents collisions. |
| JWT Implementation | (1) `jjwt` dependency, (2) Standard JDK `HmacSHA256` + Jackson | **Option 2**: Zero extra transitive dependencies, RFC 7519 `HS256` standard, transparent constant-time verification (`MessageDigest.isEqual`) easy to explain in defence. |
| Overlap Detection | (1) App-level `SELECT` overlap check inside `@Transactional`, (2) Postgres `EXCLUDE USING gist` | **Option 1**: Works identically on both H2 (`MODE=PostgreSQL`) in tests and PostgreSQL in production without requiring `btree_gist` extension privileges. |
| Analytics SQL | (1) Native/JPQL aggregate queries (`JOIN`, `GROUP BY`, `HAVING`), (2) In-memory Java stream aggregation | **Option 1**: Demonstrates real relational SQL (`INNER`/`LEFT JOIN`, `SUM`, `COUNT`, `ROUND`, `HAVING`) directly in the database layer for 5.0 assessment. |

## 4. Relational Schema (`cb_*` prefix)
1. `cb_users` (`id`, `username` UNIQUE, `password_hash`, `full_name`, `student_id`, `role` [`STUDENT` | `ADMIN`])
2. `cb_rooms` (`id`, `code` UNIQUE, `name`, `building`, `capacity`, `room_type`, `active`)
3. `cb_equipment` (`id`, `asset_tag` UNIQUE, `name`, `category`, `quantity_total`, `available`)
4. `cb_bookings` (`id`, `user_id` FK -> `cb_users.id`, `room_id` FK -> `cb_rooms.id`, `title`, `notes`, `start_time`, `end_time`, `status` [`PENDING` | `APPROVED` | `REJECTED` | `CANCELLED`], `created_at`)
5. `cb_booking_equipment` (`id`, `booking_id` FK -> `cb_bookings.id` ON DELETE CASCADE, `equipment_id` FK -> `cb_equipment.id`, `quantity`, UNIQUE `(booking_id, equipment_id)`)

## 5. REST API Contract
- `GET /api/info` (public): application metadata, team IDs, health status.
- `POST /api/auth/login` (public): verifies username/password, returns `{ token, user }`.
- `POST /api/auth/register` (public): creates a `STUDENT` account and returns `{ token, user }`.
- `GET /api/auth/me` (authenticated): returns current authenticated principal.
- `GET /api/rooms` (public) & `GET /api/rooms/{id}` (public): list/filter rooms (`?building=`, `?minCapacity=`, `?q=`, `?activeOnly=`).
- `POST /api/rooms`, `PUT /api/rooms/{id}`, `PATCH /api/rooms/{id}/status` (`ADMIN` only): create/update/toggle rooms.
- `GET /api/equipment` (public), `POST /api/equipment`, `PUT /api/equipment/{id}` (`ADMIN` write): manage lab/presentation equipment.
- `GET /api/bookings` (authenticated: students see own bookings unless `scope=schedule` approved view; admins see all; supports `?status=`, `?roomId=`).
- `POST /api/bookings` (authenticated): validates window, room active flag, time overlap (`409 Conflict`), and equipment quantity (`409 Conflict`), saves booking (`PENDING` for students, `APPROVED` option or pending review).
- `PATCH /api/bookings/{id}/status` (`ADMIN` for `APPROVED`/`REJECTED`; owner or `ADMIN` for `CANCELLED`): validates state transitions & re-checks overlap before approving.
- `DELETE /api/bookings/{id}` (owner if `PENDING`/`CANCELLED`, or `ADMIN`): deletes booking.
- `GET /api/analytics/utilization` (`ADMIN` or authenticated summary): room utilization (`LEFT JOIN` + `GROUP BY` + approved hours), equipment demand (`INNER JOIN` + `HAVING`), and booking status breakdown.

## 6. Team Collaboration Split (`74378` & `72564`)
- **Student `74378` (Repository Owner):** Spring Boot architecture, Flyway `V1`/`V2` migrations, JWT + Spring Security RBAC, Room/Equipment CRUD, Booking overlap transaction service, static web portal UI, Dockerfile + Render deployment.
- **Student `72564` (Collaborator via Fork + Pull Requests):** SQL Analytics & Utilization Reporting (`AnalyticsRepository`, `AnalyticsController`, `AnalyticsService`, `examples/sql/analytics.sql`, `AnalyticsIntegrationTest`), UI Analytics dashboard panel, and end-to-end API validation docs.
