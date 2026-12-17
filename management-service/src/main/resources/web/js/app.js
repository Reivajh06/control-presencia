// Management frontend: one shell, navigation filtered by role (ADMIN sees "Management" sections too).

const DAYS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"];
const DAY_SHORT = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
const STATUS = {
	available: { label: "Available", badge: "ok" },
	away: { label: "Away", badge: "warn" },
	offline: { label: "Offline", badge: "" },
	missed: { label: "Missed check-in", badge: "danger" },
};
// server-side AssistanceStatus (GET /api/management/employees/status); `dot` reuses the presence colors
const ASSISTANCE = {
	PRESENT: { label: "Present", badge: "ok", dot: "available" },
	LATE: { label: "Late", badge: "warn", dot: "away" },
	ABSENT: { label: "Absent", badge: "danger", dot: "missed" },
	CHECKOUT_PENDING: { label: "Check-out pending", badge: "warn", dot: "away" },
	LEFT_EARLY: { label: "Left early", badge: "warn", dot: "away" },
	UPCOMING: { label: "Upcoming", badge: "", dot: "offline" },
	DONE: { label: "Done", badge: "", dot: "offline" },
	OFF: { label: "Off shift", badge: "", dot: "offline" },
};
const ALERTING = ["LATE", "ABSENT", "CHECKOUT_PENDING", "LEFT_EARLY"]; // what the boss gets pinged about
const PICKABLE = ["available", "away"]; // user-chosen presence, only while checked in; offline/missed come from attendance
const LOG_TYPES = {
	MISSED_CHECK_IN: { label: "Missed check-in", badge: "danger", icon: "alert", text: "did not check in" },
	MISSED_CHECK_OUT: { label: "Missed check-out", badge: "danger", icon: "logout", text: "did not check out" },
	LATE_CHECK_IN: { label: "Late check-in", badge: "warn", icon: "clock", text: "checked in late" },
	DAY_OFF_REQUEST: { label: "Day-off request", badge: "", icon: "palm", text: "requested days off" },
};
// ShiftIncident from datahub's history, evaluated against the schedule in force that day
const INCIDENTS = {
	LATE: { label: "Late", badge: "warn" },
	EARLY_LEAVE: { label: "Left early", badge: "warn" },
	OUT_OF_SCHEDULE: { label: "Out of schedule", badge: "" },
	NO_CHECKOUT: { label: "No check-out", badge: "danger" },
};
const TEMPLATE_KINDS = {
	CONTINUOUS: { label: "Continuous", icon: "clock", hint: "One block per day, e.g. office 08:00–15:00" },
	SPLIT: { label: "Split", icon: "copy", hint: "Morning + afternoon, e.g. 08:00–13:00 and 15:00–18:00" },
	ROTATING: { label: "Rotating shift", icon: "calendar", hint: "Morning/afternoon/night turns, can cross midnight" },
	ON_CALL: { label: "On-call", icon: "bell", hint: "Guard duty, long or overnight coverage" },
};
let templates = null;
const loadTemplates = async () => templates ??= await api("GET", "/api/templates").catch(() => []);
const slotsText = slots => slots.map(s => `${s.start}–${s.end}`).join(" + ");
const LOCALE = "en-GB"; // English text, 24h clock, Monday-first dates
const TITLES = {
	today: "Today", calendar: "Calendar", "days-off": "My days off", history: "History",
	team: "Team", inbox: "Inbox", tokens: "Invite tokens", settings: "Settings",
};
const ADMIN_VIEWS = ["team", "inbox", "tokens", "settings"];

let me, settings, attendance = "offline", teamDept = "all", logFilter = "all", inboxTab = "requests", historyEmp, historyRange;
const removing = new Set(); // employee ids deleted here whose account registration hasn't removed yet
const viewEl = document.getElementById("view");
const isAdmin = () => me.role === "ADMIN";
const checkedIn = () => PICKABLE.includes(attendance); // "missed" means NOT checked in

// ---------- small helpers ----------
const isoDate = d => d.toLocaleDateString("sv"); // yyyy-mm-dd in local time
const dayName = d => DAYS[(d.getDay() + 6) % 7];
const shiftsOn = (schedule, date) => schedule.workDays.find(w => w.day === dayName(date))?.shifts ?? [];
const shiftHours = x => ((minutes(x.end) - minutes(x.start) + 1440) % 1440) / 60; // end < start = overnight shift
const weeklyHours = s => Math.round(s.workDays.flatMap(w => w.shifts).reduce((h, x) => h + shiftHours(x), 0) * 10) / 10;
const initials = n => n.split(" ").map(p => p[0]).slice(0, 2).join("").toUpperCase();
const statusBadge = s => `<span class="badge ${STATUS[s].badge}"><span class="dot ${s}"></span>${STATUS[s].label}</span>`;
const assistBadge = s => `<span class="badge ${ASSISTANCE[s].badge}"><span class="dot ${ASSISTANCE[s].dot}"></span>${ASSISTANCE[s].label}</span>`;
const loadAssistance = () => api("GET", "/api/management/employees/status").then(r => r.employeesStatus).catch(() => ({}));
const empty = (ico, text) => `<div class="empty">${icon(ico)}${esc(text)}</div>`;
const weekStrip = schedule => `<div class="week">${DAYS.map((d, i) =>
	`<div class="${schedule.workDays.some(w => w.day === d && w.shifts.length) ? "on" : ""}">${DAY_SHORT[i][0]}</div>`).join("")}</div>`;
const short = t => t.endsWith(":00") ? String(+t.slice(0, 2)) : t; // "09:00" -> "9", keeps calendar chips readable
// Enterprise parameters served by management as {<key>: [{name}]}; changes are saved immediately.
const NAMED_LISTS = {
	departments: { title: "Departments", icon: "building", one: "department" },
	roles: { title: "Roles", icon: "briefcase", one: "role" },
};
const loadNamed = key => api("GET", `/api/management/${key}`).then(r => r[key].map(x => x.name)).catch(() => null);
const sessionTokens = []; // registration has no list endpoint: only tokens generated during this visit are shown
const tokenItem = t => `<div class="item">${icon("key")}<div class="grow"><code>${esc(t.value)}</code><br><small class="muted">Valid for 30 minutes</small></div></div>`;
const nameOf = x => x?.name ?? x ?? null; // management sends Role/Department as {name}
const blankContract = () => { const d = new Date(); const end = new Date(d); end.setFullYear(d.getFullYear() + 1); return { start: isoDate(d), end: isoDate(end), freeDaysAllowance: 22 }; };
const weekOf = d => { const mon = new Date(d); mon.setDate(d.getDate() - (d.getDay() + 6) % 7); const sun = new Date(mon); sun.setDate(mon.getDate() + 6); return { from: isoDate(mon), to: isoDate(sun) }; };
const fmtDuration = iso => { const m = isoMinutes(iso ?? "PT0M"); return `${Math.floor(m / 60)}h ${String(m % 60).padStart(2, "0")}m`; };
const fmtDates = dates => dates.map(d => new Date(d + "T00:00").toLocaleDateString(LOCALE, { day: "numeric", month: "short" })).join(", ");

async function act(promise, okMsg) {
	try { await promise; if (okMsg) toast(okMsg); return true; }
	catch (e) { toast(e.message, "danger"); return false; }
}

// the server only knows IN/OUT; "away" is a local choice, so a checked-in user reloads as available
const loadAttendance = (fallback = "offline") => !me.id ? Promise.resolve("offline")
	: api("GET", `/api/management/employee/clock_in/${me.id}`).then(r => r.checkedIn ? "available" : "offline").catch(() => fallback);

// ---------- boot ----------
(async function init() {
	const hash = new URLSearchParams(location.hash.slice(1));
	if (hash.has("session")) {
		session.set(hash.get("session"));
		sessionStorage.setItem("ss-role", hash.get("role") ?? "EMPLOYEE");
		sessionStorage.setItem("ss-user", hash.get("user") ?? "");
		history.replaceState(null, "", location.pathname + location.search + (hash.get("role") === "ADMIN" ? "#/team" : "#/today"));
	}
	if (!DEMO && !session.get()) { location.href = REGISTRATION_URL; return; }

	const { role, username } = session.account();
	[me, settings] = await Promise.all([
		api("GET", "/api/me").catch(() => ({ id: null, name: username || "You", username, role, department: null, contract: blankContract(), schedule: { workDays: [] } })),
		api("GET", "/api/management/tolerance").then(r => ({ warningWindowMinutes: r.toleranceMinutes, departments: [] }))
			.catch(() => ({ warningWindowMinutes: 10, departments: [] })),
	]);
	// shortcut: /api/me doesn't exist yet, so find our account by username and our employee profile by id; drop once it does
	if (!me.id) {
		const account = (await api("GET", ACCOUNTS_URL).catch(() => ({ accounts: [] }))).accounts.find(a => a.username === username);
		const profile = account && (await api("GET", "/api/management/employees").catch(() => ({ employees: [] }))).employees.find(e => e.id === account.id);
		if (account) Object.assign(me, { id: account.id }, profile && { ...fromApiProfile(profile), role, department: profile.department?.name ?? null });
	}
	attendance = await loadAttendance();
	settings.departments = await loadNamed("departments") ?? settings.departments ?? [];

	document.querySelectorAll(".admin-only").forEach(el => el.classList.toggle("hidden", !isAdmin()));
	document.getElementById("me-avatar").textContent = initials(me.name);
	document.getElementById("me-name").textContent = me.name;
	renderStatus();
	document.getElementById("logout").onclick = async () => { await api("POST", "/api/logout").catch(() => {}); session.clear(); location.href = REGISTRATION_URL; };

	window.addEventListener("hashchange", route);
	route();
	checkShiftWarnings();
	setInterval(checkShiftWarnings, 20_000); // also the chime's repeat rate while a warning is up
	setInterval(() => document.querySelectorAll("[data-clock]").forEach(el => el.textContent = new Date().toLocaleTimeString(LOCALE, { hour: "2-digit", minute: "2-digit", second: "2-digit" })), 1000);
	if (isAdmin()) {
		const badges = () => refreshBadges().catch(() => {}); badges(); setInterval(badges, 30_000);
		watchAssistance(); setInterval(watchAssistance, 20_000);
	}
})();

async function route() {
	let name = location.hash.replace(/^#\/?/, "") || "today";
	if (!TITLES[name] || (ADMIN_VIEWS.includes(name) && !isAdmin())) name = "today";
	document.querySelectorAll(".nav a").forEach(a => a.classList.toggle("active", a.getAttribute("href") === `#/${name}`));
	document.getElementById("view-title").textContent = TITLES[name];
	viewEl.innerHTML = `<p class="muted">Loading…</p>`;
	try { await VIEWS[name](); } catch (e) { viewEl.innerHTML = `<div class="alert danger">${icon("alert")}${esc(e.message)}</div>`; }
}

// Boss alerts: one toast + chime each time an employee enters a status in ALERTING; the team page re-renders on any change
const lastAssistance = new Map();
let assistancePrimed = false;
async function watchAssistance() {
	const [statuses, names] = await Promise.all([loadAssistance(),
		api("GET", "/api/management/employees").then(r => new Map(r.employees.map(e => [e.id, e.name]))).catch(() => new Map())]);
	const entries = Object.entries(statuses);
	const fresh = entries.filter(([id, s]) => ALERTING.includes(s) && lastAssistance.get(id) !== s);
	const changed = entries.some(([id, s]) => lastAssistance.get(id) !== s);
	entries.forEach(([id, s]) => lastAssistance.set(id, s));
	if (fresh.length) {
		chime();
		// on page load, summarize instead of firing one toast per person
		if (!assistancePrimed && fresh.length > 1) toast(`${fresh.length} employees need attention — see Team`, "danger", "alert");
		else fresh.forEach(([id, s]) => toast(`${names.get(id) ?? "An employee"}: ${ASSISTANCE[s].label}`, ASSISTANCE[s].badge || "warn", "alert"));
	}
	if (assistancePrimed && changed && location.hash === "#/team" && !document.querySelector("dialog[open]")) route();
	assistancePrimed = true;
}

// Inbox counter = pending requests + today's misses. Only new pending requests pop up; misses are just logged.
const seenRequests = new Set();
let primed = false;
async function refreshBadges() {
	const [reqs, log] = await Promise.all([api("GET", "/api/days-off"), api("GET", "/api/log")]);
	const pending = reqs.filter(r => r.status === "PENDING");
	const misses = log.filter(e => e.date === isoDate(new Date()) && LOG_TYPES[e.type]?.badge === "danger").length;
	const el = document.getElementById("inbox-count");
	el.textContent = pending.length + misses;
	el.classList.toggle("hidden", !(pending.length + misses));
	for (const r of pending) {
		if (seenRequests.has(r.id)) continue;
		seenRequests.add(r.id);
		if (primed) toast(`${r.employeeName} requested ${r.dates.length} day(s) off`, "warn", "palm");
	}
	primed = true;
}

// ---------- presence (Teams/Discord-style status) ----------
function renderStatus() {
	document.getElementById("me-dot").className = `dot ${attendance}`;
	document.getElementById("me-status").textContent = STATUS[attendance].label;
	const menu = document.getElementById("status-menu");
	menu.innerHTML = PICKABLE.includes(attendance)
		? PICKABLE.map(s => `<button class="menu-item" data-status="${s}"><span class="dot ${s}"></span>${STATUS[s].label}${s === attendance ? icon("check") : ""}</button>`).join("")
		  + `<hr><button class="menu-item" data-attend="check-out">${icon("logout")} Check out</button>`
		: `<p class="muted" style="margin:.4em .8em">Check in to set your status.</p><button class="menu-item" data-attend="check-in">${icon("login")} Check in</button>`;
	menu.querySelectorAll("[data-status]").forEach(b => b.onclick = () => setStatus(b.dataset.status));
	menu.querySelectorAll("[data-attend]").forEach(b => b.onclick = () => attend(b.dataset.attend));
}

async function setStatus(s) {
	document.querySelector(".status-menu").open = false;
	if (!await act(api("PUT", "/api/me/status", { status: s }))) return;
	attendance = s;
	renderStatus();
	if (location.hash.includes("today") || !location.hash) route();
}

// ---------- shift start/end warnings ----------
// Two-note chime via Web Audio (no sound file). Browsers only allow audio after the first click on the page.
let audio;
document.addEventListener("pointerdown", () => { audio ??= new AudioContext(); audio.resume(); }, { once: true });
function chime() {
	if (!audio || audio.state !== "running") return;
	[[880, 0], [1320, .18]].forEach(([freq, at]) => {
		const osc = audio.createOscillator(), gain = audio.createGain(), t = audio.currentTime + at;
		osc.frequency.value = freq;
		gain.gain.setValueAtTime(.0001, t);
		gain.gain.exponentialRampToValueAtTime(.25, t + .02);
		gain.gain.exponentialRampToValueAtTime(.0001, t + .5);
		osc.connect(gain).connect(audio.destination);
		osc.start(t); osc.stop(t + .5);
	});
}
const notified = new Set();
// Yesterday's, today's and tomorrow's shifts as absolute times; end <= start means it ends the next day.
function shiftsAround(today) {
	return [-1, 0, 1].flatMap(offset => { // yesterday: night shifts still running; tomorrow: a 00:05 start warns before midnight
		const d = new Date(today); d.setDate(d.getDate() + offset); d.setHours(0, 0, 0, 0);
		return shiftsOn(me.schedule, d).map(s => {
			const start = d.getTime() + minutes(s.start) * 60000;
			let end = d.getTime() + minutes(s.end) * 60000;
			if (end <= start) end += 86400000;
			return { s, start, end };
		});
	});
}
function checkShiftWarnings() {
	const now = Date.now(), w = settings.warningWindowMinutes * 60000, inside = checkedIn();
	let html = "";
	for (const { s, start, end } of shiftsAround(new Date())) {
		let msg = null, kind = "warn";
		if (!inside && now >= start - w && now < start) msg = `Your shift starts at ${s.start}. Check in within the next ${Math.ceil((start + w - now) / 60000)} min.`;
		else if (!inside && now >= start && now <= start + w) { msg = `Your shift started at ${s.start}. Check in now — after ${settings.warningWindowMinutes} min your manager is notified.`; kind = "danger"; }
		// stable prefix: the notified key uses the first 20 chars, so the minute count must come after them
		else if (!inside && now > start + w && now < end) { msg = `Late for your ${s.start} shift (${Math.floor((now - start) / 60000)} min). Check in now — it will be recorded as late.`; kind = "danger"; }
		else if (inside && now >= end - w && now <= end + w) msg = `Your shift ends at ${s.end}. Don't forget to check out.`;
		if (!msg) continue;
		html += `<div class="alert ${kind}" style="margin-bottom:1rem">${icon("bell")}<div class="row between" style="flex:1"><b>${msg}</b>
			<button class="btn ${inside ? "danger" : "primary"}" data-attend="${inside ? "check-out" : "check-in"}">
			${icon("clock")} ${inside ? "Check out" : "Check in"}</button></div></div>`;
		const key = `${start}-${msg.slice(0, 20)}`;
		chime(); // every check, so it keeps sounding until the user acts
		if (!notified.has(key)) { // desktop popup only once per warning
			notified.add(key);
			if ("Notification" in window && Notification.permission === "granted") new Notification("ShiftShaper", { body: msg, icon: "img/logo.svg" });
		}
	}
	const banner = document.getElementById("shift-banner");
	banner.innerHTML = html;
	banner.querySelectorAll("[data-attend]").forEach(b => { b.disabled = attending; b.onclick = () => attend(b.dataset.attend); });
}

let attending = false; // one clock event at a time: a second click mid-request would send a duplicate IN/OUT
async function attend(action) {
	document.querySelector(".status-menu").open = false;
	const msg = { "check-in": "Checked in — have a good shift!", "check-out": "Checked out. See you next time!" }[action];
	if (!me.id) return toast("Your account isn't set up as an employee yet", "danger");
	if (attending) return;
	attending = true;
	document.querySelectorAll("[data-attend], [data-a]").forEach(b => b.disabled = true);
	try {
		const type = action === "check-in" ? "IN" : "OUT";
		// if the read-back fails after a successful POST, trust what we just sent rather than showing "offline"
		if (await act(api("POST", `/api/management/employee/clock_in/${me.id}`, { type, origin: "WEB" }), msg))
			attendance = await loadAttendance(type === "IN" ? "available" : "offline");
	} finally {
		attending = false;
		renderStatus(); // redraws every attend button, enabled again
		checkShiftWarnings();
		if (location.hash.includes("today") || !location.hash) route();
	}
}

// ---------- views ----------
const VIEWS = {
	async today() {
		// shortcut: days off have no backend yet, so a 404 means "none"; drop the catch once the endpoint exists
		const daysOff = await api("GET", "/api/me/days-off").catch(() => []);
		const used = daysOff.filter(d => d.status === "APPROVED").reduce((n, d) => n + d.dates.length, 0);
		const midnight = new Date().setHours(0, 0, 0, 0); // shifts overlapping today, so a night shift from yesterday still shows
		const today = shiftsAround(new Date()).filter(x => x.end > midnight && x.start < midnight + 86400000).map(x => x.s);
		const next = (() => {
			for (let i = 1; i <= 7; i++) { const d = new Date(); d.setDate(d.getDate() + i); const s = shiftsOn(me.schedule, d); if (s.length) return { d, s }; }
		})();
		const buttons = !checkedIn()
			? `<button class="btn primary block" data-a="check-in">${icon("login")} Check in</button>`
			: `<div class="seg">${PICKABLE.map(s => `<button class="btn ${s === attendance ? "selected" : ""}" data-s="${s}"><span class="dot ${s}"></span>${STATUS[s].label}</button>`).join("")}</div>
			   <button class="btn danger block" data-a="check-out">${icon("logout")} Check out</button>`;

		viewEl.innerHTML = `
		<div class="grid cols-3">
			<div class="card clock-card">
				<div class="row between"><h3>${icon("clock")} Attendance</h3>${statusBadge(attendance)}</div>
				<div class="clock-time" data-clock></div>
				<div class="muted">${new Date().toLocaleDateString(LOCALE, { weekday: "long", day: "numeric", month: "long" })}</div>
				${buttons}
				${"Notification" in window && Notification.permission === "default" ? `<button class="btn ghost" id="notif">${icon("bell")} Enable desktop reminders</button>` : ""}
			</div>
			<div class="card">
				<h3>${icon("calendar")} Today's shifts</h3>
				${today.length ? `<div class="list">${today.map(s => `<div class="item">${icon("clock")}<div class="grow"><b>${s.start} – ${s.end}</b></div></div>`).join("")}</div>`
					: empty("palm", "No shifts today. Enjoy!")}
				${next ? `<p class="muted" style="margin-top:1em">Next: <b>${next.d.toLocaleDateString(LOCALE, { weekday: "long" })}</b> ${next.s.map(s => `${s.start}–${s.end}`).join(", ")}</p>` : ""}
				<p class="muted">Reminder window: <b>${settings.warningWindowMinutes} min</b> before start and end.</p>
			</div>
			<div class="card">
				<h3>${icon("briefcase")} My week</h3>
				<div class="row between"><div><div class="stat">${weeklyHours(me.schedule)}h</div><small class="muted">per week</small></div>
				<div><div class="stat">${me.contract.freeDaysAllowance - used}</div><small class="muted">free days left</small></div></div>
				${weekStrip(me.schedule)}
				<p class="muted" style="margin-top:1em">Contract until ${new Date(me.contract.end).toLocaleDateString(LOCALE)}</p>
			</div>
		</div>`;
		viewEl.querySelectorAll("[data-a]").forEach(b => b.onclick = () => attend(b.dataset.a));
		viewEl.querySelectorAll("[data-s]").forEach(b => b.onclick = () => setStatus(b.dataset.s));
		viewEl.querySelector("#notif")?.addEventListener("click", () => Notification.requestPermission().then(() => route()));
		document.querySelectorAll("[data-clock]").forEach(el => el.textContent = new Date().toLocaleTimeString(LOCALE, { hour: "2-digit", minute: "2-digit", second: "2-digit" }));
	},

	async calendar() {
		const employees = isAdmin() ? (await api("GET", "/api/management/employees")).employees.map(fromApiProfile).map(e => ({ ...e, department: nameOf(e.department) })) : null;
		const state = { offset: 0, who: me.id, selected: new Set() };

		const draw = async () => {
			const person = state.who === me.id ? me : employees.find(e => e.id === state.who);
			const daysOff = await (state.who === me.id ? api("GET", "/api/me/days-off") : api("GET", "/api/days-off").then(all => all.filter(d => d.employeeId === state.who))).catch(() => []); // shortcut: no days-off backend yet
			const offMap = new Map(daysOff.filter(d => d.status !== "DENIED").flatMap(d => d.dates.map(x => [x, d.status])));
			const own = state.who === me.id;
			const first = new Date(); first.setDate(1); first.setMonth(first.getMonth() + state.offset);
			const startGrid = new Date(first); startGrid.setDate(1 - (first.getDay() + 6) % 7);
			const todayIso = isoDate(new Date());

			let cells = DAY_SHORT.map(d => `<div class="dow">${d}</div>`).join("");
			for (let i = 0; i < 42; i++) {
				const d = new Date(startGrid); d.setDate(startGrid.getDate() + i);
				const iso = isoDate(d), off = offMap.get(iso), inMonth = d.getMonth() === first.getMonth();
				const chips = off ? `<span class="chip ${off === "APPROVED" ? "off" : "pending"}">${off === "APPROVED" ? "Day off" : "Pending"}</span>`
					: shiftsOn(person.schedule, d).map(s => `<span class="chip" title="${s.start}–${s.end}">${short(s.start)}–${short(s.end)}</span>`).join("");
				const pickable = own && inMonth && iso > todayIso && !off;
				const cls = `day ${inMonth ? "" : "out"} ${iso === todayIso ? "today" : ""} ${state.selected.has(iso) ? "selected" : ""}`;
				const inner = `<span class="n">${d.getDate()}</span>${chips}`;
				cells += pickable
					? `<button type="button" class="${cls}" data-iso="${iso}" aria-pressed="${state.selected.has(iso)}" aria-label="${d.toLocaleDateString(LOCALE, { weekday: "long", day: "numeric", month: "long" })}, select for day off">${inner}</button>`
					: `<div class="${cls}">${inner}</div>`;
			}

			viewEl.innerHTML = `
			<div class="card">
				<div class="cal-head">
					<div class="row">
						<button class="btn icon" id="prev" aria-label="Previous month">${icon("left")}</button>
						<h2 style="margin:0;min-width:9em;text-align:center">${first.toLocaleDateString(LOCALE, { month: "long", year: "numeric" })}</h2>
						<button class="btn icon" id="next" aria-label="Next month">${icon("right")}</button>
					</div>
					${employees ? `<select id="who" style="width:auto">${employees.map(e => `<option value="${e.id}" ${e.id === state.who ? "selected" : ""}>${e.id === me.id ? "My calendar" : esc(e.name)}</option>`).join("")}</select>` : ""}
				</div>
				<div class="cal-scroll"><div class="cal">${cells}</div></div>
				<div class="legend">
					<span><i style="background:color-mix(in srgb,var(--brand) 30%,transparent)"></i>Shift</span>
					<span><i style="background:color-mix(in srgb,var(--ok) 35%,transparent)"></i>Approved day off</span>
					<span><i style="background:color-mix(in srgb,var(--warn) 35%,transparent)"></i>Pending request</span>
					${own ? `<span>${icon("palm")} Click future days to select them for a day-off request</span>` : ""}
				</div>
				${state.selected.size ? `<div class="alert warn" style="margin-top:1em"><div class="row between" style="flex:1">
					<b>${state.selected.size} day(s) selected: ${fmtDates([...state.selected].sort())}</b>
					<div class="row"><button class="btn" id="clear">Clear</button><button class="btn primary" id="send">${icon("palm")} Request days off</button></div></div></div>` : ""}
			</div>`;

			viewEl.querySelector("#prev").onclick = () => { state.offset--; draw(); };
			viewEl.querySelector("#next").onclick = () => { state.offset++; draw(); };
			viewEl.querySelector("#who")?.addEventListener("change", e => { state.who = e.target.value; state.selected.clear(); draw(); });
			viewEl.querySelectorAll("button.day").forEach(c => c.onclick = async () => {
				const iso = c.dataset.iso;
				state.selected.has(iso) ? state.selected.delete(iso) : state.selected.add(iso);
				await draw();
				viewEl.querySelector(`button.day[data-iso="${iso}"]`)?.focus(); // keep keyboard position after redraw
			});
			viewEl.querySelector("#clear")?.addEventListener("click", () => { state.selected.clear(); draw(); });
			viewEl.querySelector("#send")?.addEventListener("click", async () => {
				if (await act(api("POST", "/api/me/days-off", { dates: [...state.selected].sort() }), "Request sent to your manager")) { state.selected.clear(); draw(); }
			});
		};
		await draw();
	},

	async "days-off"() {
		const list = await api("GET", "/api/me/days-off");
		const used = list.filter(d => d.status === "APPROVED").reduce((n, d) => n + d.dates.length, 0);
		viewEl.innerHTML = `
		<div class="grid cols-3" style="margin-bottom:var(--gap)">
			<div class="card"><small class="muted">Allowance</small><div class="stat">${me.contract.freeDaysAllowance}</div></div>
			<div class="card"><small class="muted">Used</small><div class="stat">${used}</div></div>
			<div class="card row between"><div><small class="muted">Left</small><div class="stat">${me.contract.freeDaysAllowance - used}</div></div>
				<a class="btn primary" href="#/calendar">${icon("plus")} New request</a></div>
		</div>
		<div class="list">${list.length ? list.map(requestItem).join("") : empty("palm", "You haven't requested any days off yet.")}</div>`;
	},

	async history() {
		const employees = isAdmin() ? await api("GET", "/api/management/employees").then(r => r.employees).catch(() => []) : [];
		if (!isAdmin()) historyEmp = me.id;
		else if (!employees.some(e => e.id === historyEmp)) historyEmp = employees.some(e => e.id === me.id) ? me.id : employees[0]?.id;
		historyRange ??= weekOf(new Date());
		const { from, to } = historyRange;
		const shift = days => { const d = new Date(from + "T00:00"); d.setDate(d.getDate() + days); historyRange = weekOf(d); route(); };

		let history = null, error = null;
		if (historyEmp) history = await api("GET", `/api/datahub/history/${historyEmp}?from=${from}&to=${to}`).catch(e => (error = e.message, null));
		const byDay = Map.groupBy(history?.records ?? [], r => r.timestamp.slice(0, 10));
		const hours = new Map((history?.daysWorked ?? []).map(d => [d.day, d.hoursWorked]));
		const incidents = new Map((history?.daysWorked ?? []).map(d => [d.day, d.incidents ?? []]));
		const totalMinutes = [...hours.values()].reduce((n, h) => n + isoMinutes(h), 0);
		const dates = [];
		for (let d = new Date(from + "T00:00"); d <= new Date(to + "T00:00"); d.setDate(d.getDate() + 1)) dates.push(isoDate(d));
		const time = ts => ts.slice(11, 16);
		const recordChips = recs => recs.map(r => `<span class="badge ${r.type === "IN" ? "ok" : ""}" title="${esc(r.origin)}">${icon(r.type === "IN" ? "login" : "logout")}${r.type} ${time(r.timestamp)}</span>`).join(" ");

		viewEl.innerHTML = `
		<div class="row between" style="margin-bottom:1.5rem">
			<div class="row">
				${isAdmin() ? `${icon("user")}<select id="h-emp" style="width:auto" aria-label="Employee">${employees.map(e => `<option value="${e.id}" ${e.id === historyEmp ? "selected" : ""}>${esc(e.name)}</option>`).join("")}</select>` : ""}
			</div>
			<div class="row">
				<button class="btn icon ghost" id="h-prev" aria-label="Previous week">${icon("left")}</button>
				<button class="btn" id="h-week">This week</button>
				<button class="btn icon ghost" id="h-next" aria-label="Next week">${icon("right")}</button>
				<input type="date" id="h-from" value="${from}" style="width:auto" aria-label="From">
				<span class="muted">–</span>
				<input type="date" id="h-to" value="${to}" style="width:auto" aria-label="To">
			</div>
		</div>
		${!historyEmp ? empty("users", "No employees set up yet.") : error ? `<div class="alert danger">${icon("alert")}${esc(error)}</div>` : `
		<div class="grid cols-3" style="margin-bottom:var(--gap)">
			<div class="card"><small class="muted">Hours worked</small><div class="stat">${fmtDuration(`PT${Math.floor(totalMinutes / 60)}H${totalMinutes % 60}M`)}</div></div>
			<div class="card"><small class="muted">Days worked</small><div class="stat">${history.daysWorked.length}</div></div>
			<div class="card"><small class="muted">Days with incidents</small><div class="stat">${[...incidents.values()].filter(i => i.length).length}</div></div>
		</div>
		<div class="card table-wrap"><table class="table">
			<thead><tr><th>Day</th><th>Records</th><th>Incidents</th><th class="num">Worked</th></tr></thead>
			<tbody>${dates.map(date => {
				const recs = byDay.get(date) ?? [];
				return `<tr class="${recs.length ? "" : "muted"}">
					<td>${new Date(date + "T00:00").toLocaleDateString(LOCALE, { weekday: "short", day: "numeric", month: "short" })}</td>
					<td>${recs.length ? recordChips(recs) : "No records"}</td>
					<td>${(incidents.get(date) ?? []).map(i => `<span class="badge ${INCIDENTS[i]?.badge ?? ""}">${INCIDENTS[i]?.label ?? esc(i)}</span>`).join(" ")}</td>
					<td class="num">${hours.has(date) ? fmtDuration(hours.get(date)) : "—"}</td></tr>`;
			}).join("")}</tbody>
		</table></div>`}`;

		viewEl.querySelector("#h-emp")?.addEventListener("change", e => { historyEmp = e.target.value; route(); });
		viewEl.querySelector("#h-prev").onclick = () => shift(-7);
		viewEl.querySelector("#h-next").onclick = () => shift(7);
		viewEl.querySelector("#h-week").onclick = () => { historyRange = weekOf(new Date()); route(); };
		viewEl.querySelectorAll("#h-from, #h-to").forEach(input => input.onchange = () => {
			const [a, b] = [viewEl.querySelector("#h-from").value, viewEl.querySelector("#h-to").value];
			if (!a || !b) return;
			historyRange = a <= b ? { from: a, to: b } : { from: b, to: a };
			route();
		});
	},

	async team() {
		const [{ accounts }, profiles, assistance] = await Promise.all([api("GET", ACCOUNTS_URL), api("GET", "/api/management/employees").then(r => r.employees.map(fromApiProfile)).catch(() => []), loadAssistance()]);
		for (const id of removing) if (!accounts.some(a => a.id === id)) removing.delete(id); // registration caught up
		const employees = accounts.filter(a => !removing.has(a.id)).map(a => {
			const p = profiles.find(e => e.id === a.id);
			return {
				contract: blankContract(), schedule: { workDays: [] }, ...p, status: assistance[a.id] ?? "OFF",
				department: nameOf(p?.department), role: nameOf(p?.role),
				id: a.id, username: a.username, accountRole: a.accountRole, name: p?.name || a.username, configured: !!p,
			};
		});
		const groups = Map.groupBy(employees, e => e.department ?? "No department");
		const all = [...settings.departments, "No department"].filter(d => groups.has(d)).concat([...groups.keys()].filter(d => d !== "No department" && !settings.departments.includes(d)));
		if (teamDept !== "all" && !groups.has(teamDept)) teamDept = "all";
		const order = teamDept === "all" ? all : [teamDept];
		const shown = order.flatMap(d => groups.get(d));
		const counts = Object.fromEntries(Object.keys(ASSISTANCE).map(s => [s, shown.filter(e => e.configured && e.status === s).length]));
		viewEl.innerHTML = `
		<div class="row between" style="margin-bottom:1.5rem">
			<div class="row">${Object.keys(ASSISTANCE).filter(s => counts[s]).map(s => `${assistBadge(s)} <b style="margin-right:1em">${counts[s]}</b>`).join("") || `<span class="muted">Nobody set up yet</span>`}</div>
			<div class="row">${icon("building")}<select id="dept-filter" style="width:auto" aria-label="Filter by department">
				<option value="all">All departments (${employees.length})</option>
				${all.map(d => `<option value="${esc(d)}" ${d === teamDept ? "selected" : ""}>${esc(d)} (${groups.get(d).length})</option>`).join("")}</select></div>
		</div>
		${order.map(dept => `
			<div class="dept">
				<h2 class="dept-title">${icon("building")} ${esc(dept)} <span class="badge">${groups.get(dept).length}</span></h2>
				<div class="emp-grid">${groups.get(dept).map(e => `
					<div class="card emp ${e.configured ? ASSISTANCE[e.status].dot : ""}" data-id="${e.id}" tabindex="0">
						<div class="row"><div class="avatar">${initials(e.name)}</div>
							<div class="grow"><b>${esc(e.name)}</b><br><small class="muted">@${esc(e.username)}${e.accountRole === "ADMIN" ? " · admin" : ""}${e.role ? ` · ${esc(e.role)}` : ""}</small></div></div>
						<div class="row between" style="margin-top:.8em">${e.configured ? assistBadge(e.status) : `<span class="badge warn">${icon("alert")} Not set up</span>`}<small class="muted">${weeklyHours(e.schedule)}h / week</small></div>
						${weekStrip(e.schedule)}
					</div>`).join("")}</div>
			</div>`).join("")}`;
		viewEl.querySelector("#dept-filter").onchange = e => { teamDept = e.target.value; route(); };
		viewEl.querySelectorAll(".emp").forEach(c => {
			const open = () => openEmployee(employees.find(e => e.id === c.dataset.id));
			c.onclick = open; c.onkeydown = ev => ev.key === "Enter" && open();
		});
	},

	async inbox() {
		viewEl.innerHTML = `
		<div class="tabs" role="tablist" style="max-width:520px">
			<button role="tab" data-tab="requests" aria-selected="${inboxTab === "requests"}">${icon("palm")} Day-off requests</button>
			<button role="tab" data-tab="log" aria-selected="${inboxTab === "log"}">${icon("list")} Activity log</button>
		</div>
		<div id="inbox-body"></div>`;
		viewEl.querySelectorAll("[data-tab]").forEach(b => b.onclick = () => { inboxTab = b.dataset.tab; route(); });
		await VIEWS[inboxTab](viewEl.querySelector("#inbox-body"));
	},

	async requests(el = viewEl) {
		const all = await api("GET", "/api/days-off");
		const pending = all.filter(r => r.status === "PENDING");
		el.innerHTML = `
		<h2>${icon("inbox")} Pending</h2>
		<div class="list" style="margin-bottom:2rem">${pending.length ? pending.map(r => `
			<div class="item"><div class="avatar">${initials(r.employeeName)}</div>
				<div class="grow"><b>${esc(r.employeeName)}</b><br><span class="muted">${r.dates.length} day(s): ${fmtDates(r.dates)}</span></div>
				<button class="btn danger" data-deny="${r.id}">${icon("x")} Deny</button>
				<button class="btn ok" data-approve="${r.id}">${icon("check")} Approve</button></div>`).join("") : empty("check", "All caught up — no pending requests.")}</div>
		<details class="history"><summary>History (${all.filter(r => r.status !== "PENDING").length})</summary>
		<div class="list">${all.filter(r => r.status !== "PENDING").map(requestItem).join("") || empty("inbox", "Nothing here yet.")}</div></details>`;
		el.querySelectorAll("[data-approve],[data-deny]").forEach(b => b.onclick = async () => {
			const [id, verb] = b.dataset.approve ? [b.dataset.approve, "approve"] : [b.dataset.deny, "deny"];
			if (await act(api("POST", `/api/days-off/${id}/${verb}`), verb === "approve" ? "Request approved" : "Request denied")) { route(); refreshBadges(); }
		});
	},

	async log(el = viewEl) {
		const events = await api("GET", "/api/log");
		const fmtDay = iso => new Date(iso + "T00:00").toLocaleDateString(LOCALE, { weekday: "long", day: "numeric", month: "long" });
		const draw = () => {
			const shown = events.filter(e => logFilter === "all" || e.type === logFilter);
			const byDay = Map.groupBy(shown, e => e.date);
			const count = type => events.filter(e => e.type === type).length;
			el.innerHTML = `
			<p class="muted">Missed check-ins and check-outs are recorded here automatically. Reminder window: <b>${settings.warningWindowMinutes} min</b>.</p>
			<div class="row" style="margin-bottom:1.5rem">
				<button class="btn ${logFilter === "all" ? "selected" : ""}" data-f="all">${icon("list")} All <span class="badge">${events.length}</span></button>
				${Object.entries(LOG_TYPES).map(([k, t]) => `<button class="btn ${logFilter === k ? "selected" : ""}" data-f="${k}">${icon(t.icon)} ${t.label} <span class="badge ${t.badge}">${count(k)}</span></button>`).join("")}
			</div>
			${shown.length ? [...byDay].map(([day, list]) => `
				<div class="dept">
					<div class="row between dept-title"><h2 style="margin:0">${fmtDay(day)}</h2>
						<div class="row">${Object.entries(LOG_TYPES).filter(([k]) => list.some(e => e.type === k)).map(([k, t]) =>
							`<span class="badge ${t.badge}">${list.filter(e => e.type === k).length} × ${t.label.toLowerCase()}</span>`).join("")}</div></div>
					<div class="list">${list.map(e => { const t = LOG_TYPES[e.type]; return `
						<div class="item">${icon(t.icon)}
							<div class="grow"><b>${esc(e.employeeName)}</b> ${t.text}<br>
							<span class="muted">${[e.time && `at ${e.time}`, e.expected && `expected ${e.expected}`, e.detail && esc(e.detail)].filter(Boolean).join(" · ")}</span></div>
							<span class="badge ${t.badge}">${t.label}</span></div>`; }).join("")}</div>
				</div>`).join("") : empty("check", "No events of this type. Nice!")}`;
			el.querySelectorAll("[data-f]").forEach(b => b.onclick = () => { logFilter = b.dataset.f; draw(); });
		};
		draw();
	},

	async tokens() {
		viewEl.innerHTML = `
		<div class="card" style="margin-bottom:var(--gap)">
			<div class="row between"><div><h3>${icon("key")} Invite a new employee</h3><p class="muted" style="margin:0">Generate a one-time token and hand it to the person joining.</p></div>
			<button class="btn primary" id="gen">${icon("plus")} Generate token</button></div>
			<div id="new-token"></div>
		</div>
		<h3>Generated this visit</h3>
		<div class="list" id="token-list">${sessionTokens.length ? sessionTokens.map(tokenItem).join("") : empty("key", "No tokens generated yet.")}</div>`;
		viewEl.querySelector("#gen").onclick = async () => {
			let token;
			try { ({ token } = await api("POST", TOKEN_URL)); } catch (e) { return toast(e.message, "danger"); }
			sessionTokens.unshift(token);
			document.getElementById("token-list").innerHTML = sessionTokens.map(tokenItem).join("");
			document.getElementById("new-token").innerHTML = `<div class="alert ok" style="margin-top:1em"><div class="row between" style="flex:1">
				<code style="font-size:1.2rem;font-weight:700">${esc(token.value)}</code><button class="btn" id="copy">${icon("copy")} Copy</button></div></div>`;
			document.getElementById("copy").onclick = () => navigator.clipboard.writeText(token.value).then(() => toast("Token copied"));
		};
	},

	async settings() {
		const draft = structuredClone(settings); // unsaved edits must not leak into reminders/other screens
		await loadTemplates();
		const lists = Object.fromEntries(await Promise.all(Object.keys(NAMED_LISTS).map(async k => [k, await loadNamed(k)])));
		const listAction = async (key, method, name, msg) => {
			if (!await act(api(method, `/api/management/${NAMED_LISTS[key].one}/${encodeURIComponent(name)}`), msg)) return;
			lists[key] = await loadNamed(key);
			if (key === "departments" && lists.departments) settings.departments = draft.departments = lists.departments;
			draw();
		};
		const listCard = key => {
			const { title, icon: ico, one } = NAMED_LISTS[key], items = lists[key];
			return `<div class="card">
				<h3>${icon(ico)} ${title}</h3>
				${items === null ? `<div class="alert danger">${icon("alert")}Couldn't load ${key}.</div>` : `
				<div class="list" style="margin-bottom:1em">${items.length ? items.map(n => `
					<div class="item">${icon(ico)}<div class="grow">${esc(n)}</div><button class="btn icon ghost" data-list-rm="${key}" data-name="${esc(n)}" aria-label="Remove ${esc(n)}">${icon("trash")}</button></div>`).join("") : empty(ico, `No ${key} yet.`)}</div>
				<form class="row" data-list-add="${key}"><input placeholder="New ${one}" required style="flex:1" aria-label="New ${one}"><button class="btn" type="submit">${icon("plus")} Add</button></form>
				<small class="muted">Saved immediately.</small>`}
			</div>`;
		};
		const draw = () => {
			viewEl.innerHTML = `
			<div class="grid cols-3">
				<div class="card">
					<h3>${icon("bell")} Shift reminders</h3>
					<div class="field"><label for="win">Warning window (minutes)</label><input id="win" type="number" min="1" max="120" value="${draft.warningWindowMinutes}"></div>
					<p class="muted">Employees are reminded this long before a shift starts/ends. If they still haven't checked in after it, you get an alert.</p>
				</div>
				${Object.keys(NAMED_LISTS).map(listCard).join("")}
			</div>
			<div style="margin-top:var(--gap)"><button class="btn primary" id="save">${icon("check")} Save settings</button></div>
			<div class="card" style="margin-top:2rem">
				<div class="row between"><div><h3>${icon("copy")} Shift templates</h3><p class="muted" style="margin:0">Reusable shift patterns to apply in an employee's weekly schedule.</p></div>
					<button class="btn" id="t-new">${icon("plus")} New template</button></div>
				<div class="list" style="margin-top:1em">${templates.length ? templates.map(templateItem).join("") : empty("copy", "No templates yet.")}</div>
			</div>`;
			viewEl.querySelector("#win").onchange = e => draft.warningWindowMinutes = Math.max(1, +e.target.value);
			viewEl.querySelectorAll("[data-list-add]").forEach(f => f.addEventListener("submit", ev => {
				ev.preventDefault();
				const key = f.dataset.listAdd, name = f.querySelector("input").value.trim();
				if (name) listAction(key, "POST", name, `${NAMED_LISTS[key].one[0].toUpperCase()}${NAMED_LISTS[key].one.slice(1)} "${name}" added`);
			}));
			viewEl.querySelectorAll("[data-list-rm]").forEach(b => b.onclick = () => {
				const key = b.dataset.listRm;
				if (confirm(`Remove the ${NAMED_LISTS[key].one} "${b.dataset.name}"?`)) listAction(key, "DELETE", b.dataset.name, `${NAMED_LISTS[key].title.slice(0, -1)} removed`);
			});
			viewEl.querySelector("#save").onclick = async () => {
				if (await act(api("POST", "/api/management/tolerance", { toleranceMinutes: draft.warningWindowMinutes }), "Settings saved")) Object.assign(settings, structuredClone(draft));
			};
			viewEl.querySelector("#t-new").onclick = () => openTemplate(null, draw);
			viewEl.querySelectorAll("[data-t-edit]").forEach(b => b.onclick = () => openTemplate(templates.find(t => t.id === b.dataset.tEdit), draw));
			viewEl.querySelectorAll("[data-t-del]").forEach(b => b.onclick = async () => {
				const t = templates.find(x => x.id === b.dataset.tDel);
				if (!confirm(`Delete the template "${t.name}"? Schedules already using it keep their shifts.`)) return;
				if (await act(api("DELETE", `/api/templates/${t.id}`), "Template deleted")) { templates = templates.filter(x => x !== t); draw(); }
			});
		};
		draw();
	},
};

function requestItem(r) {
	const b = { PENDING: ["warn", "Pending"], APPROVED: ["ok", "Approved"], DENIED: ["danger", "Denied"] }[r.status];
	return `<div class="item">${icon("palm")}<div class="grow">${isAdmin() && r.employeeId !== me.id ? `<b>${esc(r.employeeName)}</b><br>` : ""}
		<span>${r.dates.length} day(s): ${fmtDates(r.dates)}</span></div><span class="badge ${b[0]}">${b[1]}</span></div>`;
}

// ---------- employee editor (admin) ----------
const dlg = document.getElementById("dlg");

function templateItem(t) {
	const k = TEMPLATE_KINDS[t.kind];
	return `<div class="item">${icon(k.icon)}<div class="grow"><b>${esc(t.name)}</b> <span class="badge">${k.label}</span><br><span class="muted">${slotsText(t.slots)}</span></div>
		<button class="btn icon ghost" data-t-edit="${t.id}" aria-label="Edit ${esc(t.name)}">${icon("edit")}</button>
		<button class="btn icon ghost" data-t-del="${t.id}" aria-label="Delete ${esc(t.name)}">${icon("trash")}</button></div>`;
}

function openTemplate(t, onSaved) {
	const draft = t ? structuredClone(t) : { name: "", kind: "CONTINUOUS", slots: [{ start: "09:00", end: "17:00" }] };
	document.getElementById("dlg-title").textContent = t ? "Edit template" : "New template";
	const body = document.getElementById("dlg-body");
	const read = () => {
		draft.name = body.querySelector("#t-name").value.trim();
		draft.kind = body.querySelector("#t-kind").value;
		draft.slots = [...body.querySelectorAll(".sched-row")].map(r => { const [a, b] = r.querySelectorAll("input"); return { start: a.value, end: b.value }; });
	};
	const draw = () => {
		body.innerHTML = `
			<div class="grid" style="grid-template-columns:2fr 1fr">
				<div class="field"><label for="t-name">Name</label><input id="t-name" value="${esc(draft.name)}" placeholder="e.g. Restaurant split" required></div>
				<div class="field"><label for="t-kind">Type</label><select id="t-kind">${Object.entries(TEMPLATE_KINDS).map(([k, v]) =>
					`<option value="${k}" ${k === draft.kind ? "selected" : ""}>${v.label}</option>`).join("")}</select></div>
			</div>
			<p class="muted">${TEMPLATE_KINDS[draft.kind].hint}. An end earlier than the start means the slot ends the next day.</p>
			<h3>${icon("clock")} Time slots</h3>
			${draft.slots.map((s, i) => `<div class="sched-row"><b>Slot ${i + 1}</b><input type="time" value="${s.start}" aria-label="Slot ${i + 1} start"><input type="time" value="${s.end}" aria-label="Slot ${i + 1} end">
				<button class="btn icon ghost" data-slot-del="${i}" aria-label="Remove slot ${i + 1}" ${draft.slots.length === 1 ? "disabled" : ""}>${icon("trash")}</button></div>`).join("")}
			<button class="btn ghost" id="slot-add">${icon("plus")} Add slot</button>`;
		body.querySelector("#t-kind").onchange = () => { read(); draw(); };
		body.querySelector("#slot-add").onclick = () => { read(); draft.slots.push({ start: "15:00", end: "18:00" }); draw(); };
		body.querySelectorAll("[data-slot-del]").forEach(b => b.onclick = () => { read(); draft.slots.splice(+b.dataset.slotDel, 1); draw(); });
	};
	draw();
	const foot = document.getElementById("dlg-foot");
	foot.innerHTML = `<button class="btn" onclick="dlg.close()">Cancel</button><button class="btn primary" id="t-save">${icon("check")} Save template</button>`;
	foot.querySelector("#t-save").onclick = async () => {
		read();
		if (!draft.name) return toast("Give the template a name", "danger");
		if (draft.slots.some(s => !s.start || !s.end || s.start === s.end)) return toast("Every slot needs a start and a different end time", "danger");
		const { id, ...payload } = draft;
		const ok = await act(t ? api("PUT", `/api/templates/${t.id}`, payload) : api("POST", "/api/templates", payload).then(created => draft.id = created.id), "Template saved");
		if (!ok) return;
		if (t) Object.assign(t, draft); else templates.push(draft);
		dlg.close();
		onSaved?.();
	};
	dlg.showModal();
}

function schedEditor(workDays) {
	return DAYS.map((d, i) => {
		const wd = workDays.find(w => w.day === d);
		const shifts = wd?.shifts ?? [];
		const t = wd?.templateId && templates?.find(x => x.id === wd.templateId);
		return `<div data-day="${d}" data-template="${t ? t.id : ""}" style="margin-bottom:.8em">
			${t ? `<div class="sched-row"><span></span><span class="badge" style="grid-column:span 2;justify-self:start">${icon(TEMPLATE_KINDS[t.kind].icon)} ${esc(t.name)}</span></div>` : ""}
			${shifts.map(s => `<div class="sched-row"><b>${DAY_SHORT[i]}</b><input type="time" value="${s.start}"><input type="time" value="${s.end}">
				<button class="btn icon ghost" data-del aria-label="Remove shift">${icon("trash")}</button></div>`).join("")}
			<div class="sched-row"><b class="${shifts.length ? "muted" : ""}">${shifts.length ? "" : DAY_SHORT[i]}</b>
				<button class="btn ghost" data-addshift style="grid-column:span 2;justify-content:flex-start">${icon("plus")} ${shifts.length ? "Add split shift" : "Add shift"}</button></div>
		</div>`;
	}).join("");
}
function readSched(root) {
	return {
		workDays: [...root.querySelectorAll("[data-day]")].map(el => ({
			day: el.dataset.day,
			templateId: el.dataset.template || undefined,
			shifts: [...el.querySelectorAll(".sched-row")].filter(r => r.querySelector("input"))
				.map(r => { const [a, b] = r.querySelectorAll("input"); return { start: a.value, end: b.value }; }),
		})).filter(w => w.shifts.length),
	};
}

async function openEmployee(e) {
	await loadTemplates();
	const roles = await loadNamed("roles") ?? [];
	document.getElementById("dlg-title").textContent = e.name;
	const body = document.getElementById("dlg-body");
	body.innerHTML = `
		<div class="row" style="margin-bottom:1.2em">${e.configured === false ? "" : assistBadge(e.status)}<span class="muted">@${esc(e.username)}</span></div>
		${e.configured === false ? `<div class="alert" style="margin-bottom:1.2em">${icon("alert")}No employee is assigned to this account yet. Fill in the details below to set one up, or delete the account.</div>` : ""}
		<div class="field"><label for="f-name">${icon("user")} Name</label><input id="f-name" required value="${esc(e.name)}" autocomplete="off"></div>
		<div class="field"><label for="f-role">${icon("briefcase")} Role</label>${roles.length
			? `<select id="f-role">${e.role ? "" : `<option value="" selected disabled>Choose a role…</option>`}${roles.map(r => `<option ${r === e.role ? "selected" : ""}>${esc(r)}</option>`).join("")}</select>`
			: `<div class="alert">${icon("alert")}No roles yet. Create one in Settings first.</div>`}</div>
		<div class="field"><label for="f-dept">${icon("building")} Department</label><select id="f-dept"><option value="">No department</option>
			${settings.departments.map(d => `<option ${d === e.department ? "selected" : ""}>${esc(d)}</option>`).join("")}</select></div>
		<h3>${icon("briefcase")} Contract</h3>
		<div class="grid" style="grid-template-columns:1fr 1fr 1fr">
			<div class="field"><label for="f-start">Start</label><input id="f-start" type="date" value="${e.contract.start.slice(0, 10)}"></div>
			<div class="field"><label for="f-end">End</label><input id="f-end" type="date" value="${e.contract.end.slice(0, 10)}"></div>
			<div class="field"><label for="f-free">Free days</label><input id="f-free" type="number" min="0" value="${e.contract.freeDaysAllowance}"></div>
		</div>
		<h3>${icon("calendar")} Weekly schedule <span class="badge" id="f-hours"></span></h3>
		${templates.length ? `<div class="alert" style="margin-bottom:1.2em;flex-direction:column;align-items:stretch">
			<b>${icon("copy")} Apply a template</b>
			<div class="row">
				<select id="t-pick" style="width:auto;flex:1" aria-label="Template">${templates.map(t => `<option value="${t.id}">${esc(t.name)} · ${slotsText(t.slots)}</option>`).join("")}</select>
			</div>
			<div class="row" role="group" aria-label="Days to apply it to">${DAYS.map((d, i) =>
				`<button type="button" class="btn ${i < 5 ? "selected" : ""}" data-pickday="${d}" aria-pressed="${i < 5}">${DAY_SHORT[i]}</button>`).join("")}
				<button type="button" class="btn primary" id="t-apply" style="margin-left:auto">${icon("check")} Apply</button></div>
			<small class="muted">Replaces the shifts on the selected days. Editing a day by hand detaches it from the template.</small>
		</div>` : ""}
		<div id="f-sched">${schedEditor(e.schedule.workDays)}</div>`;

	const sched = body.querySelector("#f-sched");
	const hours = () => body.querySelector("#f-hours").textContent = `${weeklyHours(readSched(sched))}h / week`;
	sched.onclick = ev => {
		const add = ev.target.closest("[data-addshift]"), del = ev.target.closest("[data-del]");
		if (!add && !del) return;
		const current = readSched(sched);
		const day = (add ?? del).closest("[data-day]").dataset.day;
		let wd = current.workDays.find(w => w.day === day);
		if (wd) delete wd.templateId; // hand-edited: no longer the template's shape
		if (add) { if (!wd) current.workDays.push(wd = { day, shifts: [] }); wd.shifts.push({ start: "09:00", end: "17:00" }); }
		else { const rows = [...del.closest("[data-day]").querySelectorAll(".sched-row")].filter(r => r.querySelector("input")); wd.shifts.splice(rows.indexOf(del.closest(".sched-row")), 1); }
		sched.innerHTML = schedEditor(current.workDays); hours();
	};
	sched.oninput = ev => {
		const dayEl = ev.target.closest("[data-day]");
		if (dayEl?.dataset.template) { dayEl.dataset.template = ""; dayEl.querySelector(".badge")?.closest(".sched-row").remove(); }
		hours();
	};
	hours();
	body.querySelectorAll("[data-pickday]").forEach(b => b.onclick = () => {
		const on = b.getAttribute("aria-pressed") !== "true";
		b.setAttribute("aria-pressed", on); b.classList.toggle("selected", on);
	});
	body.querySelector("#t-apply")?.addEventListener("click", () => {
		const t = templates.find(x => x.id === body.querySelector("#t-pick").value);
		const days = [...body.querySelectorAll('[data-pickday][aria-pressed="true"]')].map(b => b.dataset.pickday);
		if (!days.length) return toast("Pick at least one day", "danger");
		const current = readSched(sched);
		current.workDays = current.workDays.filter(w => !days.includes(w.day))
			.concat(days.map(day => ({ day, templateId: t.id, shifts: structuredClone(t.slots) })));
		sched.innerHTML = schedEditor(current.workDays); hours();
		toast(`${t.name} applied to ${days.length} day(s) — remember to save`);
	});

	const foot = document.getElementById("dlg-foot");
	// each delete goes to the service that owns the data: employee -> management (registration drops the account on EMPLOYEE_REMOVAL),
	// account with no employee -> registration. Admins and yourself can't be deleted.
	const deletable = e.id !== me.id && e.accountRole !== "ADMIN";
	const del = e.configured === false
		? { label: "Delete account", ask: `Delete the account @${e.username}? It has no employee assigned.`, call: () => api("DELETE", accountUrl(e.id)), done: "Account deleted" }
		: { label: "Delete employee", ask: `Delete ${e.name}? Their login account is removed too. This cannot be undone.`, call: () => api("DELETE", `/api/management/employee/${e.id}`), done: `${e.name} removed` };
	foot.innerHTML = `${deletable ? `<button class="btn danger" id="f-delete" style="margin-right:auto">${icon("trash")} ${del.label}</button>` : ""}
		<button class="btn" onclick="dlg.close()">Cancel</button><button class="btn primary" id="f-save">${icon("check")} ${e.configured === false ? "Set up employee" : "Save changes"}</button>`;
	foot.querySelector("#f-delete")?.addEventListener("click", async () => {
		if (!confirm(del.ask)) return;
		if (!await act(del.call(), del.done)) return;
		// registration drops the account asynchronously (EMPLOYEE_REMOVAL), so the next accounts list may still have it
		if (e.configured !== false) removing.add(e.id);
		dlg.close(); route();
	});
	foot.querySelector("#f-save").onclick = async () => {
		const schedule = readSched(sched);
		if (schedule.workDays.some(w => w.shifts.some(s => !s.start || !s.end || s.start === s.end))) return toast("Every shift needs a start and a different end time", "danger");
		const name = body.querySelector("#f-name").value.trim(), role = body.querySelector("#f-role")?.value, department = body.querySelector("#f-dept").value || null;
		if (!name) return toast("The employee needs a name", "danger");
		if (!role) return toast(roles.length ? "Choose a role" : "Create a role in Settings first", "danger");
		const contract = { start: body.querySelector("#f-start").value, end: body.querySelector("#f-end").value, freeDaysAllowance: +body.querySelector("#f-free").value };
		if (!contract.start || !contract.end || contract.end < contract.start) return toast("The contract needs a start and an end after it", "danger");
		const update = { name, role: { name: role }, department: department && { name: department }, contract, schedule };
		if (await act(api("POST", `/api/management/employee/${e.id}`, toApiProfile(update)), e.configured === false ? `${name} is set up` : "Employee updated")) {
			dlg.close();
			if (e.id === me.id) Object.assign(me, { name, department, contract, schedule });
			route();
		}
	};
	dlg.showModal();
}
