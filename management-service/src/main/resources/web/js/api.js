// Management API client + the contract the backend is expected to implement.
//
//   GET    /api/me                         -> Me {id, name, username, role:"ADMIN"|"EMPLOYEE", department, schedule, contract}
//   GET    /api/management/employee/clock_in/{employeeId}   -> {checkedIn, since}   (since = time of the last clock event, null if none)
//   POST   /api/management/employee/clock_in/{employeeId}   {type:"IN"|"OUT", origin:"WEB"}   (server sets the timestamp)
//   PUT    /api/me/status                  {status:"available"|"away"}  presence, only while checked in (visual only)
//   GET    /api/me/days-off                -> DayOff[]
//   POST   /api/me/days-off                {dates:["2026-12-24", ...]}
//   GET    /api/registration/accounts -> {accounts:[{id, username, accountRole}]}  (admin; served by registration-service)
//   GET    /api/management/employees              -> {employees: Employee[]}  (admin; employee id = account id)
//   GET    /api/management/employees/status       -> {employeesStatus: {[employeeId]: "OFF"|"UPCOMING"|"PRESENT"|"LATE"|"ABSENT"|"CHECKOUT_PENDING"|"DONE"}}
//   POST   /api/management/employee/{accountId}   {name, role:{name}, department:{name}|null, contract, schedule}   (admin; assigns the employee to the account)
//   DELETE /api/management/employee/{accountId}   (admin; publishes EMPLOYEE_REMOVAL, registration then removes the account)
//   DELETE /api/registration/account/{id}    (admin; only for accounts with no employee assigned; served by registration-service)
//   GET    /api/days-off                   -> DayOff[] of everyone (admin)
//   POST   /api/days-off/{id}/approve | /deny             (admin)
//   GET    /api/log                        -> Event[] newest first (admin)
//            Event {id, type:"MISSED_CHECK_IN"|"MISSED_CHECK_OUT"|"LATE_CHECK_IN"|"DAY_OFF_REQUEST", employeeName, date:"yyyy-mm-dd", time?, expected?, detail?}
//   POST   /api/registration/token -> {token: {value, createdAt}}   (admin; served by registration-service, no list endpoint)
//   GET    /api/management/roles | /departments   -> {roles:[{name}]} | {departments:[{name}]}   (admin)
//   POST | DELETE /api/management/role/{name} | /department/{name}   (admin; role names are stored lowercase)
//   GET    /api/management/tolerance -> {toleranceMinutes}   (falls back to 10 min if unreachable)
//   POST   /api/management/tolerance {toleranceMinutes}   (admin; > 0; in memory, back to 10 on restart)
//   GET    /api/templates                  -> ShiftTemplate[]   (admin)
//   POST   /api/templates | PUT /api/templates/{id}   ShiftTemplate without id   (admin)
//   DELETE /api/templates/{id}             (admin; days already using it keep their shifts)
//            ShiftTemplate {id, name, kind:"CONTINUOUS"|"SPLIT"|"ROTATING"|"ON_CALL", slots:[{start:"08:00", end:"13:00"}]}
//   POST   /api/logout
//
// Auth: "Authorization: Bearer <session>" header; session arrives from registration-service in the URL fragment.
// Schedule JSON mirrors the domain model, but with LocalTime-style "HH:mm" shift times:
//   {workDays:[{day:"MONDAY", templateId?:"t2", shifts:[{start:"09:00", end:"13:00"}]}]}
//   templateId = which template generated the day's shifts (dropped when the day is edited by hand).

const DEMO = new URLSearchParams(location.search).get("demo"); // ?demo=admin | ?demo=employee -> in-memory mock

const session = {
	get: () => sessionStorage.getItem("ss-session"),
	set: t => sessionStorage.setItem("ss-session", t),
	clear: () => ["ss-session", "ss-role", "ss-user"].forEach(k => sessionStorage.removeItem(k)),
	// role/username come from registration's login, used until management serves /api/me
	account: () => ({ role: sessionStorage.getItem("ss-role"), username: sessionStorage.getItem("ss-user") }),
};

async function api(method, path, body) {
	if (DEMO) return mockApi(method, path, body);
	const res = await fetch(path, {
		method,
		headers: { "Content-Type": "application/json", Authorization: `Bearer ${session.get()}` },
		body: body === undefined ? undefined : JSON.stringify(body),
	});
	if (res.status === 401) { session.clear(); location.href = REGISTRATION_URL; throw new Error("Session expired"); }
	const text = await res.text();
	if (!res.ok) {
		let message = text;
		try { message = JSON.parse(text).message || text; } catch { /* not JSON: show it as is */ }
		throw new Error(message || `Request failed (${res.status})`);
	}
	return text ? JSON.parse(text) : null;
}

// management speaks java.time as ISO strings: LocalDateTime "2026-01-01T00:00", LocalTime "09:00", Duration "PT8H"
const minutes = hhmm => { const [h, m] = hhmm.split(":").map(Number); return h * 60 + m; };
const hhmm = mins => `${String(Math.floor(mins / 60) % 24).padStart(2, "0")}:${String(mins % 60).padStart(2, "0")}`;
const isoMinutes = iso => { const [, h = 0, m = 0] = /PT(?:(\d+)H)?(?:(\d+)M)?/.exec(iso).map(x => +x || 0); return h * 60 + m; }; // Duration "PT1H30M" -> 90
const toApiProfile = ({ contract, schedule, ...rest }) => ({
	...rest,
	contract: { ...contract, start: `${contract.start}T00:00`, end: `${contract.end}T00:00` },
	schedule: { workDays: schedule.workDays.map(({ day, shifts }) => ({ day, shifts: shifts.map(({ start, end }) => {
		const mins = (minutes(end) - minutes(start) + 1440) % 1440; // end before start = shift crosses midnight
		return { timeSlots: [{ start, duration: `PT${Math.floor(mins / 60)}H${mins % 60}M` }] };
	}) })) },
});
const fromApiProfile = ({ contract, schedule, ...rest }) => ({
	...rest,
	contract: contract && { ...contract, start: String(contract.start).slice(0, 10), end: String(contract.end).slice(0, 10) },
	schedule: schedule && { workDays: schedule.workDays.map(({ day, shifts }) => ({ day, shifts: shifts.flatMap(s => s.timeSlots.map(({ start, duration }) => {
		return { start: start.slice(0, 5), end: hhmm(minutes(start) + isoMinutes(duration)) };
	})) })) },
});

// same origin: nginx routes /api/registration/* to registration and serves its login page at /
const TOKEN_URL = "/api/registration/token";
const ACCOUNTS_URL = "/api/registration/accounts";
const accountUrl = id => `/api/registration/account/${id}`;
const REGISTRATION_URL = DEMO ? "../../../../../registration-service/src/main/resources/web/index.html?demo" : "/";

// ---------------- demo mock ----------------
// shortcut: whole mock lives here so the UI can be clicked through before the backend exists; delete once endpoints are real.
const wk = (days, start, end) => ({ workDays: days.map(day => ({ day, shifts: [{ start, end }] })) });
const MF = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"];
const fromTemplate = (days, t) => ({ workDays: days.map(day => ({ day, templateId: t.id, shifts: structuredClone(t.slots) })) });
const TEMPLATES = [
	{ id: "t1", name: "Office day", kind: "CONTINUOUS", slots: [{ start: "08:00", end: "15:00" }] },
	{ id: "t2", name: "Restaurant split", kind: "SPLIT", slots: [{ start: "08:00", end: "13:00" }, { start: "15:00", end: "18:00" }] },
	{ id: "t3", name: "Hospital night", kind: "ROTATING", slots: [{ start: "22:00", end: "06:00" }] },
	{ id: "t4", name: "Weekend on-call", kind: "ON_CALL", slots: [{ start: "10:00", end: "22:00" }] },
];
const contract = (n = 22) => ({ start: "2026-01-01", end: "2027-12-31", freeDaysAllowance: n });
const nowHHMM = (d = 0) => { const t = new Date(Date.now() + d * 60000); return `${String(t.getHours()).padStart(2, "0")}:${String(t.getMinutes()).padStart(2, "0")}`; };
const todayName = () => ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"][new Date().getDay()];

const db = {
	settings: { warningWindowMinutes: 10, departments: ["Kitchen", "Front desk", "Management"] },
	templates: TEMPLATES,
	roles: [{ name: "cook" }, { name: "receptionist" }, { name: "waiter" }],
	departments: [{ name: "Kitchen" }, { name: "Front desk" }, { name: "Management" }],
	employees: [
		{ id: "a1", name: "Laura Boss", username: "laura", role: "ADMIN", department: "Management", status: "available", contract: contract(30), schedule: wk(MF, "08:00", "16:00") },
		// shift starting in 8 minutes so the warning banner shows up in the demo
		{ id: "e1", name: "Javier Ruiz", username: "javier", role: "EMPLOYEE", job: "receptionist", department: "Front desk", status: "offline", contract: contract(), schedule: { workDays: [...wk(MF, "09:00", "17:00").workDays.filter(w => w.day !== todayName()), { day: todayName(), shifts: [{ start: nowHHMM(8), end: nowHHMM(8 * 60) }] }] } },
		{ id: "e2", name: "Marta Gil", username: "marta", role: "EMPLOYEE", job: "receptionist", department: "Front desk", status: "available", contract: contract(), schedule: wk(MF, "07:00", "15:00") },
		{ id: "e3", name: "Ana Torres", username: "ana", role: "EMPLOYEE", job: "cook", department: "Kitchen", status: "away", contract: contract(), schedule: wk(["WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"], "12:00", "20:00") },
		{ id: "e4", name: "Pablo Díaz", username: "pablo", role: "EMPLOYEE", job: "cook", department: "Kitchen", status: "missed", contract: contract(), schedule: fromTemplate(MF, TEMPLATES[1]) },
		{ id: "e5", name: "Lucía Vega", username: "lucia", role: "EMPLOYEE", department: null, status: "offline", contract: contract(), schedule: fromTemplate(["SATURDAY", "SUNDAY"], TEMPLATES[3]) },
	],
	unassigned: [{ id: "n1", username: "newhire", role: "EMPLOYEE" }], // registered with a token, no employee yet
	daysOff: [
		{ id: "d1", employeeId: "e1", employeeName: "Javier Ruiz", dates: ["2026-12-24", "2026-12-26"], status: "PENDING" },
		{ id: "d2", employeeId: "e3", employeeName: "Ana Torres", dates: ["2026-12-31"], status: "PENDING" },
		{ id: "d3", employeeId: "e1", employeeName: "Javier Ruiz", dates: ["2026-12-04"], status: "APPROVED" },
	],
	log: [
		{ id: "x1", employeeName: "Pablo Díaz", type: "MISSED_CHECK_IN", expected: "08:00", date: new Date().toLocaleDateString("sv") },
		{ id: "x4", employeeName: "Marta Gil", type: "LATE_CHECK_IN", time: "07:12", expected: "07:00", date: new Date().toLocaleDateString("sv") },
		{ id: "x2", employeeName: "Ana Torres", type: "MISSED_CHECK_OUT", expected: "20:00", date: "2026-12-09" },
		{ id: "x3", employeeName: "Ana Torres", type: "DAY_OFF_REQUEST", time: "18:40", detail: "31 Dec", date: "2026-12-09" },
		{ id: "x5", employeeName: "Javier Ruiz", type: "DAY_OFF_REQUEST", time: "10:05", detail: "24 Dec, 26 Dec", date: "2026-12-08" },
	],
};

async function mockApi(method, path, body) {
	await new Promise(r => setTimeout(r, 120));
	const meId = DEMO === "admin" ? "a1" : "e1";
	const me = db.employees.find(e => e.id === meId);
	const route = `${method} ${path.replace(/\/[a-z]\d+(?=\/|$)/, "/:id")}`;
	const id = path.match(/\/([a-z]\d+)(?=\/|$)/)?.[1];
	const clone = x => structuredClone(x);
	const named = path.match(/^\/api\/management\/(role|department)\/(.+)$/);
	if (named) {
		const list = named[1] === "role" ? db.roles : db.departments;
		const name = named[1] === "role" ? decodeURIComponent(named[2]).toLowerCase() : decodeURIComponent(named[2]);
		if (method === "POST") { if (list.some(x => x.name === name)) throw new Error(`${named[1]} ${name} already exists`); list.push({ name }); }
		if (method === "DELETE") { const i = list.findIndex(x => x.name === name); if (i >= 0) list.splice(i, 1); }
		return null;
	}
	switch (route) {
		case "GET /api/management/roles": return { roles: clone(db.roles) };
		case "GET /api/management/departments": return { departments: clone(db.departments) };
		case "GET /api/me": return clone(me);
		case "GET /api/management/employee/clock_in/:id": { const e = db.employees.find(e => e.id === id); return { checkedIn: ["available", "away"].includes(e.status), since: null }; }
		case "POST /api/management/employee/clock_in/:id": db.employees.find(e => e.id === id).status = body.type === "IN" ? "available" : "offline"; return null;
		case "PUT /api/me/status": me.status = body.status; return null;
		case "GET /api/me/days-off": return clone(db.daysOff.filter(d => d.employeeId === meId));
		case "POST /api/me/days-off": db.daysOff.push({ id: "d" + Date.now(), employeeId: meId, employeeName: me.name, dates: body.dates, status: "PENDING" }); return null;
		case "GET /api/registration/accounts": return { accounts: [...db.employees, ...db.unassigned].map(e => ({ id: e.id, username: e.username, accountRole: e.role })) };
		case "DELETE /api/registration/account/:id": db.unassigned = db.unassigned.filter(a => a.id !== id); return null;
		case "GET /api/management/employees/status": return { employeesStatus: Object.fromEntries(db.employees.map(e => [e.id, { available: "PRESENT", away: "LATE", missed: "ABSENT" }[e.status] ?? "OFF"])) };
		case "GET /api/management/employees": return clone({ employees: db.employees.map(e => toApiProfile({ ...e, role: e.job ? { name: e.job } : null, department: e.department && { name: e.department } })) });
		case "POST /api/management/employee/:id": {
			const { role, department, ...rest } = fromApiProfile(body);
			let e = db.employees.find(x => x.id === id);
			if (!e) { const a = db.unassigned.find(x => x.id === id); db.unassigned = db.unassigned.filter(x => x !== a); db.employees.push(e = { ...a, status: "offline" }); }
			Object.assign(e, rest, { job: role.name, department: department?.name ?? null }); return null;
		}
		case "DELETE /api/management/employee/:id": db.employees = db.employees.filter(e => e.id !== id); return null;
		case "GET /api/days-off": return clone(db.daysOff);
		case "POST /api/days-off/:id/approve": db.daysOff.find(d => d.id === id).status = "APPROVED"; return null;
		case "POST /api/days-off/:id/deny": db.daysOff.find(d => d.id === id).status = "DENIED"; return null;
		case "GET /api/log": return clone(db.log);
		case "POST /api/registration/token": return { token: { value: crypto.randomUUID(), createdAt: new Date().toISOString() } };
		case "GET /api/templates": return clone(db.templates);
		case "POST /api/templates": { const t = { ...body, id: "t" + Date.now() }; db.templates.push(t); return clone(t); }
		case "PUT /api/templates/:id": Object.assign(db.templates.find(t => t.id === id), body); return null;
		case "DELETE /api/templates/:id": db.templates = db.templates.filter(t => t.id !== id); return null;
		case "GET /api/management/tolerance": return { toleranceMinutes: db.settings.warningWindowMinutes };
		case "POST /api/management/tolerance": db.settings.warningWindowMinutes = body.toleranceMinutes; return null;
		case "POST /api/logout": return null;
	}
	throw new Error(`Mock: no route for ${method} ${path}`);
}
