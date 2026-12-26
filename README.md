# Vistula Campus Room & Equipment Booking Portal

Shared Semester Project for **Team Project - IT** (Vistula University, Winter 2026/2027).

## Team & Individual Contributions

| Team Member | Student ID | GitHub Account | Primary Responsibilities & Contributions |
| :--- | :---: | :--- | :--- |
| Member 1 | **74378** | [`vistula-team-project-74378`](https://github.com/vistula-team-project-74378) | Spring Boot 3.5 project setup, Flyway `V1`/`V2` migrations (`cb_*` schema), stateless `HS256` JWT & Spring Security RBAC, Room & Equipment CRUD APIs, `@Transactional` double-booking & equipment stock guard, web console UI, Docker & Render deployment |
| Member 2 | **72564** | [`vistula-team-project-72564`](https://github.com/vistula-team-project-72564) | SQL Utilization & Equipment Demand Analytics module (`AnalyticsRepository`, `AnalyticsService`, `AnalyticsController` via Pull Request), practical PostgreSQL reference script (`examples/sql/analytics.sql`), live Analytics UI view, integration tests & API verification |

## Deployment & Collaboration Links

- **Public Deployed Application:** https://vistula-campus-booking.onrender.com
- **Swagger / OpenAPI UI:** https://vistula-campus-booking.onrender.com/swagger-ui.html
- **Primary GitHub Repository (`74378`):** https://github.com/vistula-team-project-74378/vistula-campus-booking
- **Partner Pull Request (`72564 -> 74378`, Merged):** https://github.com/vistula-team-project-74378/vistula-campus-booking/pull/1

### Demo Test Accounts (Safe Non-Personal Credentials)

The login panel includes 1-click Demo Sign-In buttons for quick verification:

| Role | Username | Password | Capabilities |
| :--- | :--- | :--- | :--- |
| `STUDENT` | `student74378` | `demo74378` | Browse rooms/equipment, create bookings, cancel/delete own bookings, view approved schedule & utilization |
| `STUDENT` | `student72564` | `demo72564` | Independent student account to test cross-student overlap conflicts (`409 Conflict`) and ownership RBAC (`403 Forbidden`) |
| `ADMIN` | `admin` | `admin2026` | Approve or reject bookings, create/pause campus rooms, add/edit equipment, inspect utilization analytics |

## Functional Overview

1. **Rooms & Equipment Catalog (`GET /api/rooms`, `GET /api/equipment`):** Publicly browsable inventory with search by code/name/type, building filter, and minimum capacity filter.
2. **Role-Based JWT Auth (`POST /api/auth/login`, `POST /api/auth/register`):** Passwords hashed with BCrypt; stateless `HS256` JWT tokens carry `uid`, `sub`, `role`, and `studentId`.
3. **Transactional Double-Booking Prevention (`POST /api/bookings`):** Inside `@Transactional`, validates `endTime > startTime`, checks `cb_bookings` for overlapping `PENDING`/`APPROVED` slots (`existing.start < newEnd AND existing.end > newStart`), and verifies total concurrent equipment units before persisting (`409 Conflict` on contention).
4. **Approval Workflow (`PATCH /api/bookings/{id}/status`):** Staff admins approve or reject `PENDING` bookings (re-checking overlap before approval); owners or admins may cancel active bookings.
5. **Relational SQL Utilization Analytics (`GET /api/analytics/utilization`):** Native PostgreSQL queries using `LEFT JOIN` + `GROUP BY` (including rooms with 0 bookings) and `INNER JOIN` + `GROUP BY` + `HAVING` across M:N equipment reservations.

## Architecture & Database Schema

![Application Architecture](doc/architecture.png)

### Relational Model (`cb_` Isolated Prefix, Managed by Flyway)

![Database ER Diagram](doc/er-diagram.png)

- `cb_users` (`1 : N` -> `cb_bookings`)
- `cb_rooms` (`1 : N` -> `cb_bookings`)
- `cb_bookings` (`M : N` <-> `cb_equipment` via `cb_booking_equipment` with `quantity` and `UNIQUE (booking_id, equipment_id)`)

## REST API Reference

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/info` | Public | Application metadata and health (`UP`) |
| `POST` | `/api/auth/login` | Public | Authenticate user and receive JWT token |
| `POST` | `/api/auth/register` | Public | Register a new `STUDENT` account |
| `GET` | `/api/auth/me` | Authenticated | Return active user profile |
| `GET` | `/api/rooms` | Public | List/filter rooms (`?building=`, `?minCapacity=`, `?q=`, `?activeOnly=`) |
| `POST` | `/api/rooms` | `ADMIN` | Add a campus room (`201 Created`, `409` on duplicate code) |
| `PATCH` | `/api/rooms/{id}/status` | `ADMIN` | Toggle room active/maintenance state |
| `GET` | `/api/equipment` | Public | List/filter campus equipment |
| `POST` | `/api/equipment` | `ADMIN` | Add campus equipment asset |
| `GET` | `/api/bookings` | Authenticated | List own bookings (`ADMIN` sees all; `?scope=schedule` shows approved slots) |
| `POST` | `/api/bookings` | Authenticated | Create reservation with optional equipment (`409` on overlap/insufficient stock) |
| `PATCH` | `/api/bookings/{id}/status` | Owner / `ADMIN` | `APPROVED`/`REJECTED` (`ADMIN`), `CANCELLED` (Owner or `ADMIN`) |
| `DELETE` | `/api/bookings/{id}` | Owner / `ADMIN` | Delete non-approved booking (or any booking as `ADMIN`) |
| `GET` | `/api/analytics/utilization` | Authenticated | Room utilization & equipment demand SQL report (`?minUnits=1`) |

### Example Requests

```bash
# 1. Authenticate as Student 74378
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"student74378","password":"demo74378"}' | jq -r '.token')

# 2. Create a room + equipment reservation
curl -X POST http://localhost:8080/api/bookings \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "roomId": 3,
    "title": "Team Defence Rehearsal",
    "notes": "Requires dual-HDMI dock",
    "startTime": "2027-01-10T10:00:00Z",
    "endTime": "2027-01-10T12:00:00Z",
    "equipment": [{"equipmentId": 4, "quantity": 1}]
  }'

# 3. Query relational SQL utilization analytics
curl -H "Authorization: Bearer $TOKEN" \
  "http://localhost:8080/api/analytics/utilization?minUnits=1"
```

## Running Locally & Testing

### Prerequisites
- Java 21 LTS (`java -version`)
- No external database needed locally (default profile starts H2 in `MODE=PostgreSQL` and executes Flyway `V1`/`V2`)

### 1. Run Automated Unit & Integration Tests

```bash
.\mvnw.cmd test   # Windows
./mvnw test       # macOS / Linux
```

### 2. Start the Application Locally

```bash
.\mvnw.cmd spring-boot:run   # Windows
./mvnw spring-boot:run       # macOS / Linux
```

Open `http://localhost:8080/` (or Swagger UI at `http://localhost:8080/swagger-ui.html`).

## Deploying on Render + Supabase PostgreSQL

1. Create a Web Service on Render connected to `vistula-team-project-74378/vistula-campus-booking` using **Docker** runtime (`Dockerfile`).
2. Set environment variables in Render (`Environment` tab) using your Supabase **Session Pooler** (IPv4) connection details:
   - `SPRING_PROFILES_ACTIVE=postgres`
   - `DB_URL=jdbc:postgresql://<POOLER_HOST>:5432/postgres`
   - `DB_USER=postgres.<PROJECT_REF>`
   - `DB_PASSWORD=<YOUR_SUPABASE_DB_PASSWORD>`
   - `JWT_SECRET=<RANDOM_32_PLUS_CHAR_SECRET>`
3. On boot, Flyway initializes `cb_*` tables (`cb_flyway_history` tracks migrations cleanly without colliding with other tables) and `DemoDataSeeder` creates the demo accounts and starter schedule if `cb_bookings` is empty.

## Screenshots

### Rooms Catalog & Reservation Composer
![Rooms & Booking Workspace](doc/screenshot-catalog.png)

### Reservations Ledger & Admin Approvals
![Reservations Ledger](doc/screenshot-bookings.png)

### Relational SQL Utilization Analytics
![Utilization Analytics](doc/screenshot-analytics.png)
