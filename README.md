<p align="center">
  <img src="management-service/src/main/resources/web/img/logo.svg" alt="ShiftShaper logo" width="220">
</p>

<h1 align="center">ShiftShaper</h1>

<p align="center">
  A presence-control system: Java services that own the rules, an event broker that connects them, a datalake that records every fact, and a web frontend for clocking in, checking presence and defining schedules.
</p>

---

## Contents

1. [Objective](#1-objective)
2. [Quick start](#2-quick-start)
3. [Requirements and dependencies](#3-requirements-and-dependencies)
4. [Build and run](#4-build-and-run)
5. [System architecture](#5-system-architecture)
6. [Backend: hexagonal architecture](#6-backend-hexagonal-architecture)
7. [Schedule types](#7-schedule-types)
8. [Presence: clock-ins and status](#8-presence-clock-ins-and-status)
9. [Events, datalake and persistence](#9-events-datalake-and-persistence)
10. [Communication contract](#10-communication-contract)
11. [Data model](#11-data-model)
12. [Frontend](#12-frontend)
13. [Own contributions](#13-own-contributions)
14. [Screenshots](#14-screenshots)
15. [Verification](#15-verification)
16. [Known limits](#16-known-limits)
17. [Repository structure](#17-repository-structure)
18. [AI Usage](#18-ai-usage)

---

## 1. Objective

ShiftShaper is the *proyecto extraordinario* for *Ingeniería de Software 2* (ULPGC): a system to register attendance, define schedules and check whether people keep to them.

What it does:

- **Clock in and out** from the browser; the server sets the time and rejects incoherent clock-ins (duplicate, out without in, no schedule, outside the contract).
- **Define schedules** per employee: continuous office days, split shop/restaurant days, and night or on-call shifts that cross midnight.
- **Show live presence** for the whole team (present, late, absent, checkout pending, done...) with alerts for the manager, evaluated against each schedule with a configurable tolerance.
- **Query history** by person and period, with the hours worked per day.
- **Record every fact** (accounts, employees, clock-ins, changes) as an event in an append-only **datalake**, so the record is traceable even for people who were deleted.
- Accounts are invitation-only: an admin generates a one-time token, the new person signs up with it, and the admin assigns them a role, department, contract and schedule.

---

## 2. Quick start

You need **JDK 21**, **Maven** and **Docker** running (`java -version` and `mvn -v` must both report 21). All commands run from the repository root.

**1. Start the infrastructure** (RabbitMQ and nginx):

```bash
docker compose up -d --wait
```

**2. Build every module once** with the root `pom.xml`. It builds and installs the five modules in dependency order:

```bash
mvn install -DskipTests          # drop -DskipTests to also run the 108 tests
```

**3. Start the modules in this order, one terminal each**, waiting for each to finish starting before the next:

```bash
mvn -q -f communication-service/pom.xml exec:java -Dexec.mainClass=reivajh06.shiftshaper.CommunicationEntrypoint
java -jar datahub/target/datahub-1.0-SNAPSHOT.jar
java -jar management-service/target/management-service-1.0-SNAPSHOT.jar
java -jar registration-service/target/registration-service-1.0-SNAPSHOT.jar
```

| # | Module | Port | Why this order |
| --- | --- | --- | --- |
| 1 | communication-service | — | Declares the `shiftshaper.events` exchange in RabbitMQ (it is a library, so it runs through `exec:java`) |
| 2 | datahub | 6464 | Subscribes to every event, so it must be listening before anyone publishes |
| 3 | management-service | 6363 | Main app and API |
| 4 | registration-service | 6262 | Login page; on the first start it prints the registration token |

In IntelliJ, the same thing: after step 2, run the four entry points (`CommunicationEntrypoint`, `DatahubEntrypoint`, `ManagementEntrypoint`, `RegistrationEntrypoint`) in that order, with the repository root as the working directory (the default).

Without arguments every module uses the defaults below. To change them, pass optional positional arguments: `[port] [database path] [event broker port]` (communication-service takes only `[event broker port]`). They are positional, so to set the broker port pass the first two as well:

```bash
java -jar management-service/target/management-service-1.0-SNAPSHOT.jar 7363 data/management.db 5673
```

A wrong argument (a port that is not a number, a port already in use, an unreachable broker) stops the module with an error instead of leaving it half started. If you change a service's port, change its `upstream` in [nginx/default.conf](nginx/default.conf) too, or `localhost:8000` will not reach it.

**4. Open http://localhost:8000.** On the first start the registration-service console prints a **registration token**. Sign up with it: that first account is the **admin**. To fill the app with fictional people instead, run `python scripts/seed_demo.py` (see [Demo data](#demo-data)).

**Stopping and resetting.** Stop the four processes (Ctrl+C) and `docker compose down`. All data lives in `temp/` (SQLite databases and the datalake): delete it to start from scratch. Stop the services before `mvn clean` or `mvn install` again: on Windows a running jar is locked.

Each module is still a standalone Maven project (none uses the root `pom.xml` as `<parent>`), so it can also be built on its own with `mvn install` in its folder, after the modules it depends on.

---

## 3. Requirements and dependencies

| Requirement | Version | Notes |
| --- | --- | --- |
| JDK | **21** | `maven.compiler.source/target = 21` in every module. |
| Maven | 3.9+ | Any recent Maven works. |
| Docker | 24+ | Runs RabbitMQ and nginx ([docker-compose.yml](docker-compose.yml)). |
| Python | 3.10+ | Optional: only for the demo seed script. |

Main libraries: Javalin 7.3.0 (HTTP + static files), Gson 2.15.0 (JSON), sqlite-jdbc 3.53.4.0, RabbitMQ `amqp-client` 5.36.0, slf4j-simple, JUnit 5.11.4 for tests.

---

## 4. Build and run

### Modules

| Module | Kind | Port | What it is |
| --- | --- | --- | --- |
| `shifts-library` | library | — | Shared domain model, ports, events and infrastructure helpers (HTTP handler, SQLite base, JSON datalake). |
| `communication-service` | library | — | `RabbitMqEventBroker`, the `EventBroker` adapter used by every service. |
| `registration-service` | service | **6262** | Accounts, invitation tokens, login sessions. Serves the login/sign-up page. |
| `management-service` | service | **6363** | Employees, roles, departments, schedules, clock-ins, presence status. Serves the main app. |
| `datahub` | service | **6464** | Subscribes to every event and writes it to the datalake; answers history queries. |

Each one depends on the ones above it. The root [`pom.xml`](pom.xml) only aggregates them: no module declares it as `<parent>`, so any module can still be built on its own (`mvn install` in its folder, after the ones above it), or moved to another repository.

### Infrastructure

[docker-compose.yml](docker-compose.yml) runs only infrastructure; the Java services run on the host.

| Container | Port | Role |
| --- | --- | --- |
| `rabbitmq` | 5672 (AMQP), 15672 (UI, guest/guest) | Topic exchange `shiftshaper.events` |
| `nginx` | **8000** | Single entry point; routes by path ([nginx/default.conf](nginx/default.conf)) |

| Path | Goes to |
| --- | --- |
| `/api/registration/*`, `/` | registration-service (6262) |
| `/api/datahub/*` | datahub (6464) |
| `/api/*`, `/app/` | management-service (6363) |

Because everything is served from `localhost:8000`, the browser sees a single origin: no CORS configuration is needed.

### Configuration and data

All paths are relative to the working directory (run the services from the repository root). `temp/` is git-ignored and created on start.

| What | Default | Argument |
| --- | --- | --- |
| HTTP port | datahub 6464, management 6363, registration 6262 | 1st |
| Registration database | `temp/registration.db` (SQLite) | 2nd |
| Management database | `temp/management.db` (SQLite) | 2nd |
| Datalake | `temp/datalake/<event_type>/<yyyy-mm-dd>.jsonl` | 2nd (the folder) |
| RabbitMQ port | `5672` | 3rd (1st for communication-service) |
| RabbitMQ host | `localhost` | fixed |

To start from scratch, stop the services and delete `temp/`.

### Demo data

[`scripts/seed_demo.py`](scripts/seed_demo.py) fills a running instance with fictional people, so the screens have something to show. It uses only the public HTTP API (the same calls the frontend makes) and only Python's standard library: nothing to install.

1. Start everything as in the [Quick start](#2-quick-start).
2. For a clean slate, stop the services, delete `temp/` and start them again. On an empty database the script's first account, `boss`, becomes the **admin**.
3. Run it from the repository root:

   ```bash
   python scripts/seed_demo.py                         # against nginx on http://localhost:8000
   python scripts/seed_demo.py http://localhost:8000   # or any other base URL
   ```

4. Log in at http://localhost:8000 with any of the printed usernames and the password `demo1234`.

| Username | Shows |
| --- | --- |
| `boss` | Admin: Team, Invite tokens, Settings |
| `office`, `restaurant`, `nurse`, `oncall` | The schedule types: continuous office hours, split restaurant shifts, night shifts, weekend on-call |
| `ontime`, `late`, `absent` | Today's scenarios, placed around the moment the script runs: present, late, absent |
| `soon` | Log in as her to see the start-of-shift reminder (her shift starts 8 minutes after the run) |

It is safe to run again: accounts, roles and departments are reused and employees are overwritten. Each run adds new clock-ins and moves today's scenarios to the current time. If the database already had accounts, `boss` is not admin; the script says so, and you log in with your own admin instead.

### Frontend without a backend

Both web apps have an in-memory mock, useful to click through the screens: open `management-service/src/main/resources/web/index.html?demo=admin` (or `?demo=employee`) with any static file server.

---

## 5. System architecture

```mermaid
flowchart LR
    subgraph Browser["Browser"]
        LOGIN["Login / sign-up page"]
        APP["Main app<br/>attendance · history · team · schedules"]
        API["api.js<br/>(HTTP adapter)"]
        APP --> API
    end

    NGINX["nginx :8000<br/>routes by path"]

    subgraph Services["Java 21 services"]
        REG["registration-service :6262"]
        MAN["management-service :6363"]
        HUB["datahub :6464"]
    end

    MQ{{"RabbitMQ<br/>topic exchange<br/>shiftshaper.events"}}
    RDB[("SQLite<br/>registration.db")]
    MDB[("SQLite<br/>management.db")]
    DL[("Datalake<br/>JSONL per event type and day")]

    LOGIN -->|HTTP + JSON| NGINX
    API -->|"HTTP + JSON<br/>Bearer session"| NGINX
    NGINX --> REG & MAN & HUB
    REG --> RDB
    MAN --> MDB
    REG -->|publish| MQ
    MAN -->|publish| MQ
    MQ -->|"employee.removed"| REG
    MQ -->|"# (everything)"| HUB
    HUB --> DL
```

| Piece | Responsibility | It does **not** |
| --- | --- | --- |
| Frontend | Collect the user's intent, show what the services return | decide whether a clock-in is valid, compute status or hours |
| registration-service | Accounts, password hashes, invitation tokens, sessions | know about schedules |
| management-service | Employees, roles, departments, schedules, contract, clock-ins, live status | store passwords |
| datahub | Archive every event; answer history queries from the archive | validate anything |
| RabbitMQ | Tell other services that something happened | answer questions (queries go over HTTP) |

**Why two kinds of communication.** Services *tell* each other what happened through events (fire and forget: management does not know datahub exists). Clients *ask* questions over HTTP and wait for the answer. A query is not a fact, so it never goes through the broker.

**Why the datalake and the databases both hold clock-ins.** The SQLite databases are the operational state of each service (current employees, their last clock-in). The datalake is the permanent, append-only record: when an employee is deleted, their rows are deleted from management, but every event about them stays in the datalake.

---

## 6. Backend: hexagonal architecture

The domain lives in `shifts-library` and knows nothing about HTTP, JSON, SQLite or RabbitMQ. Each service is a set of adapters around it.

```mermaid
flowchart TB
    subgraph Driving["Driving side"]
        HTTP["HTTP clients"]
        BUS["Events from RabbitMQ"]
    end

    subgraph Lib["shifts-library — the application core"]
        MODEL["domain.model<br/>Employee, Contract, Schedule,<br/>WorkDay, Shift, TimeSlot, ClockIn..."]
        PORTS["ports<br/>ManagementDatabase, RegistrationDatabase,<br/>EventBroker, Datalake"]
        HTTPCORE["infrastructure.http<br/>EndpointOperator, EndpointHandler,<br/>EndpointContext"]
    end

    subgraph Adapters["Adapters (per module)"]
        JAV["Javalin APIs<br/>ManagementApi, RegistrationApi, DatahubApi"]
        OPS["Operators (one per use case)<br/>RegisterClockInOperator, AssignEmployeeOperator..."]
        SQL["SqliteManagementDatabase<br/>SqliteRegistrationDatabase"]
        RMQ["RabbitMqEventBroker"]
        JDL["JsonDatalake"]
    end

    HTTP --> JAV --> OPS
    BUS --> RMQ
    OPS --> MODEL
    OPS --> PORTS
    SQL -.->|implements| PORTS
    RMQ -.->|implements| PORTS
    JDL -.->|implements| PORTS
```

### Packages and classes

| Package (`reivajh06.shiftshaper...`) | Role | Main classes |
| --- | --- | --- |
| `architecture.domain.model` | Domain vocabulary. Pure data, no I/O. | `Employee`, `Contract`, `Role`, `Department`, `ClockIn`, `ClockInType`, `Origin`, `ShiftIncident`, `Account`, `Session`, `RegistrationToken` |
| `architecture.domain.model.schedule` | How a schedule is represented. | `Schedule`, `WorkDay`, `Shift`, `TimeSlot` |
| `architecture.domain.services` | Domain rules shared by several services. | `ShiftEvaluator` |
| `architecture.events` | Facts that services publish. | `Event`, `EventType` |
| `architecture.ports` | **Output ports** defined by the application. | `ManagementDatabase`, `RegistrationDatabase`, `EventBroker`, `Datalake` |
| `infrastructure.http` | Framework-free request handling. | `EndpointOperator`, `EndpointHandler`, `EndpointContext`, `HttpStatus` |
| `infrastructure.javalin` | **Input adapter** base. | `JavalinApi`, `JavalinEndpointContext` |
| `infrastructure.sqlite`, `infrastructure.datalake` | Shared **output adapter** helpers. | `SqliteDatabase`, `ResultMapper`, `JsonDatalake` |
| `manager` (management-service) | Use cases and status rules. | `ManagementApi`, `EmployeeStatusEvaluator`, `AssistanceTolerance`, `operators/*` |
| `manager.database` | **Output adapter** for `ManagementDatabase`. | `SqliteManagementDatabase` |
| `registration` (registration-service) | Accounts and sessions. | `RegistrationApi`, `EventHandler`, `operators/*` |
| `datahub` (datahub) | History read from the datalake. | `DatahubApi`, `EmployeeHistoryOperator`, `schemas/*` |
| `eventbroker` (communication-service) | **Output adapter** for `EventBroker`. | `RabbitMqEventBroker` |

### How a request flows

Every endpoint is one `EndpointOperator<Input, Output>`: it declares how to parse its body, what it does, and its success code. `EndpointHandler` wraps every operator the same way, so error handling is written once:

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant J as Javalin route
    participant H as EndpointHandler
    participant O as RegisterClockInOperator
    participant D as ManagementDatabase
    participant B as EventBroker

    C->>J: POST /api/management/employee/clock_in/{id} {type, origin}
    J->>H: handle(JavalinEndpointContext)
    H->>O: parseInput(body)  (fails → 400 "Malformed request body")
    H->>O: run(ctx, input)
    O->>D: employee exists? else 404
    O->>O: schedule assigned? not a duplicate? not OUT before IN?<br/>inside the contract period? else 400
    O->>D: registerClockIn(clockIn)
    O->>B: publish(CLOCK_IN)
    H-->>C: success code, or {error, message}
```

### How the hexagon is applied here (and its honest limits)

- **Domain without frameworks.** `architecture/` imports no Javalin, Gson, JDBC or AMQP class. Operators see an `EndpointContext` interface, not Javalin's `Context`, so they are tested with a fake context and no server.
- **Swappable adapters.** Persistence, the broker and the datalake are behind ports. The tests replace RabbitMQ with an in-memory `RecordingBroker` and use a temporary SQLite file, without changing any operator.
- **Time is an input.** Operators that depend on "now" (`RegisterClockInOperator`, `EmployeeStatusEvaluator`) receive a `java.time.Clock`, so tests fix the date instead of depending on when they run.
- **Use cases are operators.** There are no separate per-use-case input interfaces: an operator *is* the use case's entry point. For a project this size, extra interfaces would only add classes.
- **One rule, two services.** Whether a shift was late, left early, out of schedule or never closed is decided by `ShiftEvaluator` in `shifts-library`. management uses it for the live status and datahub for the history, so the two screens cannot disagree about what "late" means.
- **Not fully by the book.** `EmployeeStatusEvaluator` (which turns "now" and the last clock-in into a status) lives in management-service rather than in the shared domain, because it is the only place that uses it; the shift rules it relies on are the shared ones.

---

## 7. Schedule types

A **schedule** is a list of `WorkDay`s (one per weekday worked). Each work day has `Shift`s, and each shift has one or more `TimeSlot`s: a start time and a duration. A duration is used instead of an end time so that a slot can **cross midnight** without special cases.

```text
Schedule
└── WorkDay (MONDAY ... SUNDAY)
    └── Shift
        └── TimeSlot (start: LocalTime, duration: Duration)   end() = start + duration
```

| Type | How it is modelled | Example |
| --- | --- | --- |
| **Continuous** (office) | One shift, one slot per day — `Shift.continuous(slot)` | Mon–Fri 09:00 + `PT8H` |
| **Split** (shop, restaurant) | One shift with two slots — `Shift.split(morning, afternoon)` | Mon–Sat 08:00 + `PT5H` and 15:00 + `PT3H` |
| **Night / rotating** (hospital) | A slot whose duration crosses midnight | Wed–Sun 22:00 + `PT8H` (ends 06:00 the next day) |
| **On call** (guard) | A long slot on the days of the guard | Sat–Sun 10:00 + `PT12H` |

Rotation is expressed by which weekdays carry which slots. `ShiftEvaluator.slotsAround` turns a schedule into concrete slots for **yesterday, today and tomorrow**, so a night shift that started yesterday is still "now" at 03:00. Both the live status and the history use it.

An employee **must** have a schedule: assigning an employee without one is rejected, and so is clocking in with an empty one.

### Schedule templates

A **template** is a named weekly schedule, such as *Cook*, *Receptionist* or *Night nurse*: most workplaces give everyone in a job the same basic schedule. The admin creates them in *Settings* and, when setting up an employee, applies one to fill in the weekly schedule, which can still be adjusted by hand before saving.

Applying a template **copies** its schedule into the employee; the employee keeps no reference to it. So:

- deleting or recreating a template never changes an existing employee's schedule, nor how their past clock-ins are judged;
- the status and history evaluation only ever see a `Schedule`, exactly as before templates existed.

Templates live in management's `schedule_templates` table (`name` is the key, compared ignoring case; the schedule is stored as JSON). Their name must be unique, and a template must have at least one work day, because an employee with an empty schedule cannot clock in.

---

## 8. Presence: clock-ins and status

### Clock-in rules (REQ 9, 12)

The client sends only `{type: "IN" | "OUT", origin: "WEB"}`; **the server sets the timestamp**. `RegisterClockInOperator` rejects:

| Case | Response |
| --- | --- |
| Unknown employee | `404` |
| Malformed id or body, missing `type`/`origin`, unknown `type` | `400 Malformed request body` |
| Employee without a schedule (or an empty one) | `400` |
| Same type as the last clock-in (IN after IN, OUT after OUT) | `400` |
| OUT with no previous IN | `400` |
| Date outside the employee's contract (`start`–`end`) | `400 Cannot clock in outside contract boundaries` |

Clock-ins outside the scheduled hours are **not** rejected: they are facts, and they show up as *late*, *left early* or *checkout pending* in the status and as incidents in the history. Blocking them would hide exactly what a manager needs to see.

### Daily status (REQ 10)

Status is **derived when it is read**, never stored: `EmployeeStatusEvaluator` compares each employee's last clock-in with their slots, using the configurable **tolerance** (minutes, default 10).

| Status | Meaning |
| --- | --- |
| `OFF` | No shift now |
| `UPCOMING` | A shift starts within the tolerance and they have not clocked in yet |
| `PRESENT` | Clocked in on time |
| `LATE` | Clocked in after start + tolerance |
| `ABSENT` | Shift started more than the tolerance ago and no clock-in |
| `CHECKOUT_PENDING` | Shift ended and they are still clocked in |
| `LEFT_EARLY` | Clocked out before the end of the shift minus the tolerance |
| `DONE` | Shift worked and clocked out |

The team screen polls this status and alerts the manager (toast + sound) when someone becomes `LATE`, `ABSENT`, `CHECKOUT_PENDING` or `LEFT_EARLY`.

### Shift incidents: one rule for both services

A **shift** here is one IN and the OUT that follows it. `ShiftEvaluator` (in `shifts-library`) receives the schedule, the tolerance and the shift's IN and OUT, finds the scheduled slot that IN opens, and returns its incidents:

| `ShiftIncident` | When |
| --- | --- |
| `LATE` | IN after the slot start + tolerance |
| `EARLY_LEAVE` | OUT before the slot end − tolerance |
| `OUT_OF_SCHEDULE` | The IN does not open any slot (between its start − tolerance and its end) of yesterday, today or tomorrow |
| `NO_CHECKOUT` | The shift has no OUT yet |

```mermaid
flowchart LR
    SE["ShiftEvaluator<br/>(shifts-library)"]
    MAN["management-service<br/>EmployeeStatusEvaluator"] -->|"slotsAround, leftEarly"| SE
    HUB["datahub<br/>EmployeeHistoryOperator"] -->|"incidentsOf"| SE
    MAN --> LIVE["Team board<br/>LATE · LEFT_EARLY · ..."]
    HUB --> HIST["History<br/>incidents per day"]
```

Incidents are **derived, never stored**, like the status. The datalake keeps only the facts (clock-ins, schedules, tolerance changes); the judgement is recomputed when it is read.

### History and hours worked (REQ 3, 11)

`GET /api/datahub/history/{employeeId}?from&to` returns the clock-ins of a person and, per day, the hours worked and the incidents. It reads the datalake, so it also works for employees that no longer exist. `EmployeeHistoryOperator` works in this order:

1. Take the employee's `CLOCK_IN` events, sorted by time.
2. **Pair** each IN with the OUT that follows it. An IN with nothing after it is an open shift (0 hours, `NO_CHECKOUT`).
3. A shift **belongs to the day of its IN**, whatever day its OUT falls on: a night shift from 22:00 to 06:00 counts entirely on the day it started.
4. **Filter** by that day (`from` and `to` are optional and inclusive). A shift inside the range brings its OUT even if the OUT is after `to`; an OUT whose IN is before `from` belongs to an earlier shift and is left out.
5. **Group by day**: add up the hours of the day's shifts and collect their incidents.

Incidents are evaluated with the **schedule and tolerance in force when the shift started**: the latest `EMPLOYEE_REGISTRATION` of that employee and the latest `TOLERANCE_CHANGED` before the IN (10 minutes if the tolerance was never changed). Changing someone's schedule today does not turn last week's shifts into incidents. If no schedule is known yet, the shift is not judged.

The frontend's *History* screen shows the records, the hours and the incidents of each day, and adds up the total for the period.

---

## 9. Events, datalake and persistence

| Store | Technology | Holds | Why |
| --- | --- | --- | --- |
| Registration DB | SQLite behind `RegistrationDatabase` | Accounts, tokens, sessions | Looked up by key; owned by one service |
| Management DB | SQLite behind `ManagementDatabase` | Employees, roles, departments, clock-ins | Operational state for live status |
| **Datalake** | Append-only JSONL behind `Datalake` | Every event of every service | Traceable, auditable record that outlives deletions |

### Events

Services publish to the topic exchange `shiftshaper.events`. Each event type has a routing key:

| Event | Topic | Published by |
| --- | --- | --- |
| `ACCOUNT_REGISTRATION`, `ACCOUNT_REMOVAL` | `account.registered`, `account.removed` | registration |
| `LOGIN`, `LOGOUT` | `account.login`, `account.logout` | registration |
| `TOKEN_CREATION` | `token.created` | registration |
| `EMPLOYEE_REGISTRATION`, `EMPLOYEE_REMOVAL` | `employee.registered`, `employee.removed` | management |
| `ROLE_REGISTRATION`, `ROLE_REMOVAL` | `role.registered`, `role.removed` | management |
| `DEPARTMENT_REGISTRATION`, `DEPARTMENT_REMOVAL` | `department.registered`, `department.removed` | management |
| `CLOCK_IN` | `employee.clock_in` | management |
| `TOLERANCE_CHANGED` | `tolerance.changed` | management |
| `TEMPLATE_REGISTRATION`, `TEMPLATE_REMOVAL` | `template.registration`, `template.removal` | management |

| Subscriber | Topic | Does |
| --- | --- | --- |
| datahub | `#` | Appends every event to the datalake |
| registration | `employee.removed` | Deletes the account of a deleted employee |

### Layout

```text
temp/datalake/
├── account_registration/2026-12-16.jsonl
├── clock_in/2026-12-16.jsonl
├── employee_registration/...
├── login/  logout/  token_creation/  tolerance_changed/ ...
```

One folder per event type, one file per day, one JSON line per event. A period query only needs to open the files of the days in the range.

---

## 10. Communication contract

HTTP + JSON. Dates and times use `java.time` ISO strings: `LocalDateTime` `"2026-12-14T09:02:11"`, `LocalTime` `"09:00"`, `Duration` `"PT8H"`. Authenticated calls send `Authorization: Bearer <session>`; the session comes from `login`.

The frontend's view of the contract, with bodies, is at the top of [`api.js`](management-service/src/main/resources/web/js/api.js).

### registration-service

| Method | Route | Purpose |
| --- | --- | --- |
| `POST` | `/api/registration/account` | Sign up `{username, password, registrationToken}` |
| `POST` | `/api/registration/login` | `{username, password}` → session |
| `POST` | `/api/registration/logout` | End the session (Bearer header) |
| `POST` | `/api/registration/token` | Generate an invitation token (valid 30 min) |
| `GET` | `/api/registration/accounts` | List accounts |
| `DELETE` | `/api/registration/account/{account_id}` | Delete an account with no employee |

### management-service

| Method | Route | Purpose |
| --- | --- | --- |
| `POST` | `/api/management/employee/{account_id}` | Assign/update the employee of an account `{name, role, department?, contract, schedule}` |
| `DELETE` | `/api/management/employee/{employee_id}` | Delete an employee (registration then deletes the account) |
| `GET` | `/api/management/employees` | All employees with their schedules |
| `GET` | `/api/management/employees/status` | Live status of every employee |
| `POST` | `/api/management/employee/clock_in/{employee_id}` | Clock in or out `{type, origin}` |
| `GET` | `/api/management/employee/clock_in/{employee_id}` | `{checkedIn, since}` |
| `GET` `POST` | `/api/management/tolerance` | Read / change the tolerance `{toleranceMinutes}` |
| `GET` | `/api/management/roles`, `/departments` | Lists |
| `POST` `DELETE` | `/api/management/role/{name}`, `/department/{name}` | Create / delete (a role in use cannot be deleted) |
| `GET` | `/api/management/templates` | All schedule templates `{templates: [{name, schedule}]}` |
| `POST` | `/api/management/template` | Create a template `{name, schedule}` (400 if the name exists, ignoring case, or the schedule has no work days) |
| `DELETE` | `/api/management/template/{template_name}` | Delete a template (404 if it does not exist; employees keep their schedules) |

### datahub

| Method | Route | Purpose |
| --- | --- | --- |
| `GET` | `/api/datahub/history/{employee_id}?from=yyyy-mm-dd&to=yyyy-mm-dd` | Clock-ins and hours worked. `from` and `to` are optional inclusive filters, without them it returns the whole history |

```json
{
  "employeeId": "…", "from": "2026-12-14", "to": "2026-12-20",
  "records": [{ "id": "…", "employeeId": "…", "type": "IN", "timestamp": "2026-12-14T09:02:11", "origin": "WEB" }],
  "daysWorked": [{ "day": "2026-12-14", "hoursWorked": "PT7H57M", "incidents": ["LATE"] }]
}
```

### Errors

Every failure has the same body, produced once by `EndpointHandler`:

```json
{ "error": "BAD_REQUEST", "message": "Cannot clock out if you have not clock in first!" }
```

| Status | When |
| --- | --- |
| `400 BAD_REQUEST` | Malformed id or body, missing required fields, incoherent clock-in, no schedule, outside the contract, invalid tolerance, duplicate username |
| `403 FORBIDDEN` | Expired invitation token |
| `404 NOT_FOUND` | Unknown employee, account, role, department, token, session; wrong login |
| `409 CONFLICT` | Role or department already exists; role still in use |
| `500 INTERNAL_SERVER_ERROR` | Unexpected error (generic message, details only in the log) |

### Sample responses

Captured on 2026-12-17 from a running instance seeded with `scripts/seed_demo.py`, through nginx on `localhost:8000`. Only fictional people, and the database was thrown away afterwards, so the ids and the session lead nowhere.

**Log in** — `POST /api/registration/login` with `{"username": "boss", "password": "demo1234"}` → `200`

```json
{ "sessionToken": "1163202e-36a5-4146-95fe-837ab350afe1", "role": "ADMIN" }
```

**One employee** from `GET /api/management/employees` → `200` (the list holds the nine seeded people)

```json
{
  "id": "6c00b8e5-1189-43c5-ab65-8bed6f9953e6",
  "name": "Tina Ontime",
  "role": { "name": "receptionist" },
  "department": { "name": "Front desk" },
  "contract": { "start": "2026-01-01T00:00", "end": "2027-12-31T00:00", "freeDaysAllowance": 22 },
  "schedule": {
    "workDays": [
      { "day": "THURSDAY", "shifts": [ { "timeSlots": [ { "start": "10:48", "duration": "PT6H" } ] } ] }
    ]
  }
}
```

**Live status** — `GET /api/management/employees/status` → `200`, one entry per employee id

```json
{
  "employeesStatus": {
    "6c00b8e5-1189-43c5-ab65-8bed6f9953e6": "PRESENT",
    "0d5952df-8ccd-4d58-90f6-ad013eff4949": "LATE",
    "e537c7a5-b970-4d26-9ad5-21483481c8f5": "UPCOMING",
    "68495419-3629-432d-b56d-1e76d62a73be": "OFF",
    "4aadb323-2e30-436a-ab10-9676b5c0eac3": "ABSENT",
    "5da6b0d3-7ca6-477a-b8c0-8ee161a5966e": "ABSENT",
    "7d891c62-9c17-4668-ace4-effb590935a1": "ABSENT",
    "81e74a27-537a-41da-ae85-e90f21bff6ff": "ABSENT",
    "8263f7d8-eae5-4165-8a65-3b420fa939cb": "ABSENT"
  }
}
```

**Current clock-in** of Leo Late (`late`) — `GET /api/management/employee/clock_in/{employee_id}` → `200`

```json
{ "checkedIn": true, "since": "2026-12-17T10:43:23.594544400" }
```

**Clock out** — `POST /api/management/employee/clock_in/{employee_id}` with `{"type": "OUT", "origin": "WEB"}` → `200`, empty body. Sending the same OUT again is rejected → `400`

```json
{
  "message": "Last clock-in of employee of id 0d5952df-8ccd-4d58-90f6-ad013eff4949 is the same as the specified one OUT",
  "error": "BAD_REQUEST"
}
```

**History** of that day — `GET /api/datahub/history/{employee_id}?from=2026-12-17&to=2026-12-17` → `200`. He clocked in 40 minutes late and out ten seconds later, hence both incidents.

```json
{
  "employeeId": "0d5952df-8ccd-4d58-90f6-ad013eff4949",
  "from": "2026-12-17",
  "to": "2026-12-17",
  "records": [
    { "id": "3f634ebf-2a4b-416d-a5ab-8afd6e157007", "employeeId": "0d5952df-8ccd-4d58-90f6-ad013eff4949",
      "type": "IN", "timestamp": "2026-12-17T10:43:23.594544400", "origin": "WEB" },
    { "id": "16cf8865-a2d8-4580-b55e-da17a26514ee", "employeeId": "0d5952df-8ccd-4d58-90f6-ad013eff4949",
      "type": "OUT", "timestamp": "2026-12-17T10:43:33.637362400", "origin": "WEB" }
  ],
  "daysWorked": [
    { "day": "2026-12-17", "hoursWorked": "PT10.042818S", "incidents": ["LATE", "EARLY_LEAVE"] }
  ]
}
```

**Tolerance** — `GET /api/management/tolerance` → `200`

```json
{ "toleranceMinutes": 10 }
```

**Duplicate role** — `POST /api/management/role/waiter` when it already exists → `409`

```json
{ "message": "Role of name waiter already exists", "error": "CONFLICT" }
```

---

## 11. Data model

```mermaid
classDiagram
    class Account { UUID id; String username; String hashPassword; AccountRole accountRole }
    class Employee { UUID id; String name }
    class Role { String name }
    class Department { String name }
    class Contract { LocalDateTime start; LocalDateTime end; int freeDaysAllowance }
    class Schedule
    class WorkDay { DayOfWeek day }
    class Shift
    class TimeSlot { LocalTime start; Duration duration }
    class ClockIn { UUID id; ClockInType type; String timestamp; Origin origin }
    class ScheduleTemplate { String name }

    Account "1" -- "0..1" Employee : same id
    Employee --> Role
    Employee --> "0..1" Department
    Employee --> Contract
    Employee --> Schedule
    Schedule --> "*" WorkDay
    WorkDay --> "*" Shift
    Shift --> "1..*" TimeSlot
    Employee "1" -- "*" ClockIn
    ScheduleTemplate --> Schedule
```

- **Person:** an `Account` (registration) and an `Employee` (management) share the same id. An account without an employee can log in but has not been set up yet.
- **Contract or assignment (REQ 8):** `Contract` gives the period in which the schedule applies; clock-ins outside it are rejected.
- **Incidents:** derived from clock-ins and the schedule by `ShiftEvaluator` (`LATE`, `EARLY_LEAVE`, `OUT_OF_SCHEDULE`, `NO_CHECKOUT`) and by the live status (`ABSENT`, `CHECKOUT_PENDING`, `LEFT_EARLY`), never stored.
- **Templates:** a `ScheduleTemplate` owns its own `Schedule`. Applying it copies that schedule into an `Employee`, so there is no link between the two.
- **Names:** role, department and template names keep the spelling they were created with but are compared ignoring case (`COLLATE NOCASE`): *kitchen* finds *Kitchen*, and creating *KITCHEN* next to it is a conflict. Employees and events always carry the stored spelling.

---

## 12. Frontend

Two web apps, plain HTML/CSS/JavaScript with no build step, each served by its service:

| App | Served by | Screens |
| --- | --- | --- |
| Login / sign-up | registration-service at `/` | Log in, sign up with an invitation token |
| Main app | management-service at `/app/` | **Today** (clock in/out, live clock, shift reminders, this week's hours against the schedule, an *Available/Away* status shown only to the user), **Calendar**, **History**; for admins: **Team** (live status), **Invite tokens**, **Settings** (roles, departments, tolerance, templates) |

The three modules the assignment asks for:

| Module | Where |
| --- | --- |
| Attendance (REQ 2) | *Today*: check in / check out and current status |
| Consultation (REQ 3) | *History* (records and hours by person and period) and *Team* (live presence and incidents) |
| Schedule definition (REQ 4) | Employee dialog in *Team* and templates in *Settings* |

All HTTP calls go through one module, [`api.js`](management-service/src/main/resources/web/js/api.js) (the replaceable communication adapter the design criteria ask for). With `?demo=admin` it swaps the network for an in-memory mock.

---

## 13. Own contributions

### Main idea: event-driven services with an auditable datalake

Services never call each other. Every change (a clock-in, a new employee, a schedule, a role, a template, a tolerance change) is published as an event to RabbitMQ, and datahub appends all of them, unmodified, to the datalake (`temp/datalake/<event_type>/<yyyy-mm-dd>.jsonl`). The *History* view and the hours and incidents are computed from that log, not from the operational database.

*Why it fits:* the assignment asks for presence events to be stored in a traceable and auditable way. An append-only log is that by construction: nothing is updated or deleted, every record keeps its time, person, type and origin, and the history of an employee survives even when management deletes them. It also keeps the services decoupled: a new consumer (a report exporter, an alerts service) only has to subscribe to the events it needs.

### Also included

- **Live presence board with alerts.** The team screen updates by itself and warns the manager (toast + chime) when someone becomes late, absent or forgets to clock out, using the same status rules the API exposes. This is the assignment's "alertas por retraso".
- **Shift reminders for employees.** *Today* warns before a shift starts and ends, with optional desktop notifications.
- **Schedule templates.** Named weekly schedules (bartender, cook, night nurse...) that an admin defines once and applies to any employee.
- **Departments and roles,** managed from the settings; the team board groups employees by department.
- **Invitation-only accounts.** Nobody can sign up without a one-time token generated by an admin.
- **Configurable tolerance** for lateness, changeable at runtime.

---

## 14. Screenshots

Captured from a running instance seeded with `scripts/seed_demo.py` (fictional people only).

### Attendance

![Attendance](docs/screenshots/today.png)

### Consultation: history by person and period

![History](docs/screenshots/history.png)

### Consultation: live team presence

![Team](docs/screenshots/team.png)

### Schedule definition

![Schedule editor](docs/screenshots/schedule.png)

---

## 15. Verification

### Automated

```bash
mvn test                    # every module, from the root
cd <module> && mvn test     # one module
```

| Module | Suite | Count | Covers |
| --- | --- | --- | --- |
| shifts-library | `DomainTest`, `InfrastructureTest`, `ShiftEvaluatorTest`, `ArgumentsHandlerTest` | 22 | Command-line arguments, schedule model, slots across midnight, endpoint handler errors, JSON, shift incidents for office, restaurant and hospital schedules |
| communication-service | `RabbitMqEventBrokerTest`, `RabbitMqEventBrokerPortTest` | 5 | Publish/subscribe and topic routing, connecting to the given or default port (tests that need RabbitMQ are skipped if it is not running) |
| datahub | `DatalakeSubscriptionTest`, `EmployeeHistoryTest`, `DatahubApiPortTest` | 11 | The API listens on the given port; Every event reaches the datalake; history pairing, night shifts at the edge of the range, open shifts, optional filters, incidents with the schedule and tolerance of their day |
| registration-service | `SqliteRegistrationDatabaseTest`, `RegistrationEndpointsTest`, `RegistrationApiPortTest` | 24 | Given port and database path; Accounts, tokens, sessions, login/logout, all error cases |
| management-service | `SqliteManagementDatabaseTest`, `ManagementEndpointsTest`, `EmployeeStatusEvaluatorTest`, `ManagementApiPortTest` | 46 | Given port and database path; Clock-in rules (duplicate, out without in, no schedule, outside the contract), employees, roles, departments, schedule templates (missing or empty data, duplicate names, delete), role and department names ignoring case, status evaluation including `LEFT_EARLY` |
| **Total** | | **108** | **All passing** (run 2026-12-17) |

### Manual checks

Run on 2026-12-17 against a fresh `git clone -b develop` (commit `23e9110`) with an empty Maven repository: `mvn clean install` passed (89 tests), then the modules were started from the clone's root in the [Quick start](#2-quick-start) order and seeded with `scripts/seed_demo.py`.

| Check (from the assignment) | Result |
| --- | --- |
| Run services and frontend from a clean clone | Pass: all four modules start, RabbitMQ shows their four connections, `/` and `/app/` load through nginx; registration printed the first-start token and signing up with it made `boss` the admin |
| Load the three example schedules (office, restaurant, hospital) | Done with the seed script (live test 2026-12-17) |
| Assign schedules to fictional people | Done with the seed script (live test 2026-12-17) |
| Clock in and out, correct case | Recorded and published; shown in *History* |
| A late arrival, an early leave or an incident shows in the query | `LATE` and `LEFT_EARLY` on the team board; `Late`, `Left early` and `No check-out` per day in *History* |
| Query records by person and period | *History* by employee and week, through nginx to datahub |
| Unknown person / duplicate clock-in / out without in / no schedule | Pass: `404` "Employee … does not exist" / `400` "Last clock-in … is the same as the specified one IN" / `400` "Cannot clock out if you have not clock in first!" / `400` "… has an empty schedule!" |
| Restart the services: clock-ins and schedules persist | Pass: after stopping and starting datahub, management and registration, the 10 employees, their schedules, the roles, an open clock-in, a day's history with its incidents and the logins were unchanged; no new token was printed |

---

## 16. Known limits

- **Authorization.** Endpoints check that the request is well-formed, but admin-only endpoints do not yet check that the session belongs to an admin.
- **Origin.** Only `WEB` exists, and it is sent by the client. With a single entry point that is enough for REQ 9; with more channels (kiosk, mobile), the server should set the origin from the entry point instead of trusting the client.
- **Status at midnight.** An IN left open from a previous day still counts as present.
- **Concurrency.** Two simultaneous clock-ins for the same person can both pass validation (no lock or unique constraint on the sequence).
- **Eventual consistency.** History is read from the datalake, which receives events through RabbitMQ: a clock-in made a moment ago may not appear yet.
- **History of deleted employees** is only in the datalake; management deletes their rows.
- **Forgotten checkouts are not corrected.** While a shift is open it is flagged (`CHECKOUT_PENDING` live, `NO_CHECKOUT` in the history). But an IN after an IN is rejected, so the employee clocks out the next time they come: that pair becomes one very long shift with no incident, and its hours are counted as they are. Admin corrections of clock-ins are not implemented.
- **Shifts last less than a day.** Slots are looked up for yesterday, today and tomorrow, both live and in the history.
- **Days off are not tracked.** The contract records how many free days an employee is entitled to (`freeDaysAllowance`, shown on *Today*), but requesting, approving and enforcing them is out of scope: a day off is not taken into account by the status or the history.
- **Templates cannot be edited.** There is no update endpoint: to change one, delete it and create it again.
- **Tolerance** is kept in memory and goes back to 10 minutes on restart without publishing an event, so after a restart the history keeps judging with the last logged change while the live status uses 10 minutes.
- **Passwords** are hashed with plain SHA-256 (no salt). Acceptable for a course project, not for production.

---

## 17. Repository structure

```text
control-presencia/
├── docker-compose.yml               # RabbitMQ + nginx
├── nginx/default.conf               # routes /api/* to each service
├── shifts-library/                  # shared domain, ports, events, HTTP/SQLite/datalake helpers
├── communication-service/           # RabbitMqEventBroker
├── registration-service/
│   └── src/main/
│       ├── java/.../registration/   # RegistrationApi, EventHandler, operators/, database/
│       └── resources/web/           # login and sign-up page
├── management-service/
│   └── src/main/
│       ├── java/.../manager/        # ManagementApi, EmployeeStatusEvaluator, operators/, database/, schemas/
│       └── resources/web/           # main app (index.html, js/, css/, img/)
├── datahub/                         # DatahubEntrypoint, DatahubApi, EmployeeHistoryOperator
└── README.md
```

Main classes to read first: `RegisterClockInOperator` (a complete use case), `ShiftEvaluator` (shift incidents), `EmployeeStatusEvaluator` (live status), `EmployeeHistoryOperator` (history), `Schedule`/`Shift`/`TimeSlot` (schedule model), `EndpointHandler` (error handling), `RabbitMqEventBroker` and `JsonDatalake`.

---

## 18. AI Usage

This section is deliberately plain about who did what.

**Tools:** Claude (Claude Code).

**Architecture and structure are mine.** I designed and implemented the split into modules and how they relate: the hexagonal architecture (domain, ports and adapters in `shifts-library`, one set of adapters per service), the event broker with its `EventType` enum and topics, which also makes every event easy to write to the datalake, the generic structure of the SQLite databases, and the clean HTTP layer (`EndpointOperator`, `EndpointHandler`, `EndpointContext` and the wrappers that keep Javalin out of the use cases). The domain model, the services' operators, the clock-in rules and the live status evaluator are also mine.

**AI as a sparring partner.** In general, Claude was used to compare and debate architectural and structural decisions, and I refined my own ideas from those discussions. Examples: keeping status and incidents derived instead of stored, answering queries over HTTP rather than through the broker, making time an input (`Clock`) so it can be tested, and crediting a shift to the day of its IN.

**Backend code written by AI.** Due to lack of time, some backend code was completed with Claude, following my design:

- *History endpoint:* I started `EmployeeHistoryOperator` and its schemas; Claude completed it (pairing INs with OUTs, filtering by the day of the IN, hours per day).
- *Shift incidents:* the idea of evaluating each shift in both management and datahub was mine; Claude implemented the shared `ShiftEvaluator` in `shifts-library`, the `LEFT_EARLY` status in `EmployeeStatusEvaluator` and the incidents in the history.
- *Small changes on request:* the `LocalDate` JSON adapter, the required-field checks in the request records, and renaming the operators with the `Operator` suffix.

**Other parts built with AI, under my direction:**

- *Frontend:* both web apps. I decided the screens and behaviours and reviewed the results.
- *Tests:* the JUnit tests of every module. They check my backend; any flaw they do not cover is a flaw of the implementation.
- *Infrastructure:* `docker-compose.yml`, the nginx configuration and the demo seed script.
- *Documentation:* this README, written from the code, the assignment document and a live run of the system.
