"""Seeds a running ShiftShaper with demo data, through its public HTTP API (the same calls the frontend makes).

    python scripts/seed_demo.py                  # against nginx on http://localhost:8000
    python scripts/seed_demo.py http://host:port

Needs RabbitMQ, nginx, registration, management (and datahub, for the datalake) running.
Safe to re-run: accounts, roles and departments are reused and employees are overwritten.
Every run adds new clock-ins and moves the "today" scenarios to the current time.
For a clean slate, stop the services and delete temp/. Run it on an empty database
and the first account it creates ("boss") becomes the admin.
All people are fictional (the assignment forbids real personal data).
"""
import json
import sys
import urllib.error
import urllib.request
from datetime import datetime, timedelta
from urllib.parse import quote

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8000").rstrip("/")
PASSWORD = "demo1234"  # demo-only credential, same for every seeded account
CONTRACT = {"start": "2026-01-01T00:00", "end": "2027-12-31T00:00", "freeDaysAllowance": 22}
WEEKDAYS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"]


def call(method, path, body=None):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method, headers={"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req) as res:
            text = res.read().decode()
            return res.status, json.loads(text) if text else None
    except urllib.error.HTTPError as e:
        text = e.read().decode()
        try:
            return e.code, json.loads(text)
        except ValueError:
            return e.code, text


def ok(status, body, what):
    if status >= 400:
        sys.exit(f"FAILED {what}: {status} {body}")
    return body


def slot(start, hours):
    return {"start": start, "duration": f"PT{hours}H"}


def week(days, *slots):
    # one shift per day; several slots in one shift = split schedule (Shift.split)
    return {"workDays": [{"day": d, "shifts": [{"timeSlots": list(slots)}]} for d in days]}


def shift_at(minutes_from_now, hours=6):
    """Today's scenario: a single shift starting relative to now (weekday follows the start across midnight)."""
    start = datetime.now() + timedelta(minutes=minutes_from_now)
    return week([start.strftime("%A").upper()], slot(start.strftime("%H:%M"), hours))


# username, display name, role, department, schedule, clock-in to send now (None = don't)
PEOPLE = [
    ("boss",       "Demo Boss",        "manager",      "Management", week(WEEKDAYS, slot("08:00", 8)), None),
    # the three schedule types the assignment requires
    ("office",     "Olivia Office",    "receptionist", "Front desk", week(WEEKDAYS, slot("09:00", 8)), None),
    ("restaurant", "Rafa Restaurant",  "waiter",       "Kitchen",    week(["TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"], slot("10:00", 4), slot("17:00", 4)), None),
    ("nurse",      "Nora Nightshift",  "nurse",        "Ward",       week(["MONDAY", "WEDNESDAY", "FRIDAY"], slot("22:00", 8)), None),
    ("oncall",     "Omar Oncall",      "doctor",       "Ward",       week(["SATURDAY", "SUNDAY"], slot("08:00", 12)), None),
    # live scenarios relative to the moment the seed runs
    ("ontime",     "Tina Ontime",      "receptionist", "Front desk", shift_at(5),   "IN"),   # clocked in just before start
    ("late",       "Leo Late",         "waiter",       "Kitchen",    shift_at(-40), "IN"),   # clocked in 40 min after start
    ("absent",     "Abel Absent",      "cook",         "Kitchen",    shift_at(-40), None),   # shift started, never clocked in
    ("soon",       "Sara Soon",        "cook",         "Kitchen",    shift_at(8),   None),   # log in as her: start-of-shift warning
]


def ensure_named(kind, names):
    have = {x["name"] for x in ok(*call("GET", f"/api/management/{kind}s"), f"list {kind}s")[f"{kind}s"]}
    for name in sorted(set(names) - have):
        ok(*call("POST", f"/api/management/{kind}/{quote(name)}"), f"create {kind} {name}")


def account_ids():
    return {a["username"]: a for a in ok(*call("GET", "/api/registration/accounts"), "list accounts")["accounts"]}


def main():
    print(f"Seeding {BASE}")
    existing = account_ids()
    for username, *_ in PEOPLE:
        if username in existing:
            continue
        token = ok(*call("POST", "/api/registration/token"), "generate token")["token"]["value"]
        ok(*call("POST", "/api/registration/account", {"username": username, "password": PASSWORD, "registrationToken": token}), f"create account {username}")
    accounts = account_ids()

    ensure_named("role", [p[2] for p in PEOPLE])
    ensure_named("department", [p[3] for p in PEOPLE])

    for username, name, role, dept, schedule, clock in PEOPLE:
        account_id = accounts[username]["id"]
        employee = {"name": name, "role": {"name": role}, "department": {"name": dept}, "contract": CONTRACT, "schedule": schedule}
        ok(*call("POST", f"/api/management/employee/{account_id}", employee), f"assign employee {username}")
        if clock:
            status, body = call("POST", f"/api/management/employee/clock_in/{account_id}", {"type": clock, "origin": "WEB"})
            if status >= 400:  # e.g. a duplicate IN on a re-run, once the backend rejects those
                print(f"  note: clock {clock} for {username} refused: {status} {body}")

    accounts = account_ids()
    print(f"\nDone. Log in at {BASE}/ with password '{PASSWORD}':")
    for username, name, role, dept, schedule, clock in PEOPLE:
        day = schedule["workDays"][0]
        first = day["shifts"][0]["timeSlots"][0]
        print(f"  {username:<11} {accounts[username]['accountRole']:<9} {name:<17} {dept:<11} {day['day'][:3]} {first['start']}{'  clocked ' + clock if clock else ''}")
    if accounts["boss"]["accountRole"] != "ADMIN":
        print("\n  'boss' isn't admin: the database already had accounts. Use your own admin, or start from an empty temp/.")


if __name__ == "__main__":
    main()
