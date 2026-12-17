// Registration frontend.
// API contract of RegistrationApi (errors: {error, message} with a 4xx/5xx status):
//   POST /api/registration/account {username, password, registrationToken} -> 200, empty body
//   POST /api/registration/token   (no body) -> {token: {value, createdAt}}  (used by the admin page in management)
//   POST /api/registration/login   {username, password} -> {sessionToken, role}
//   POST /api/registration/logout  Authorization: Bearer <sessionToken>
// First run: registration prints a setup token in its console; registering with it creates the ADMIN.
const MANAGEMENT_URL = "/app/"; // nginx serves management's frontend here (see nginx/default.conf)
// ?demo: no backend. Both modules sit at the same depth, so the peer page is reachable by a relative path.
const DEMO = new URLSearchParams(location.search).has("demo");
const DEMO_APP = "../../../../../management-service/src/main/resources/web/index.html";
if (DEMO) document.getElementById("demo-hint").classList.remove("hidden");

const tabs = document.querySelectorAll("[data-tab]");
tabs.forEach(t => t.addEventListener("click", () => showTab(t.dataset.tab)));

function showTab(name) {
	tabs.forEach(t => t.setAttribute("aria-selected", t.dataset.tab === name));
	document.getElementById("login").classList.toggle("hidden", name !== "login");
	document.getElementById("register").classList.toggle("hidden", name !== "register");
}

async function post(url, body) {
	if (DEMO) {
		if (url.endsWith("/login")) return { sessionToken: "demo", role: body.username.trim().toLowerCase() === "laura" ? "ADMIN" : "EMPLOYEE" };
		return null;
	}
	const init = { method: "POST" };
	if (body !== undefined) Object.assign(init, { headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) });
	const res = await fetch(url, init);
	const text = await res.text();
	if (!res.ok) {
		let message = text;
		try { message = JSON.parse(text).message || text; } catch { /* not JSON: show it as is */ }
		throw new Error(message || `Request failed (${res.status})`);
	}
	return text ? JSON.parse(text) : null;
}

const formData = form => Object.fromEntries(new FormData(form));

document.getElementById("register").addEventListener("submit", async e => {
	e.preventDefault();
	const form = e.target;
	if (form["r-pass2"].value !== form["r-pass"].value) return toast("Passwords do not match", "danger");
	try {
		await post("/api/registration/account", formData(form));
		toast("Account created — you can log in now");
		document.getElementById("l-user").value = form["r-user"].value;
		form.reset();
		showTab("login");
	} catch (err) { toast(err.message, "danger"); }
});

document.getElementById("login").addEventListener("submit", async e => {
	e.preventDefault();
	try {
		const { sessionToken, role } = await post("/api/registration/login", formData(e.target));
		if (DEMO) { location.href = `${DEMO_APP}?demo=${role === "ADMIN" ? "admin" : "employee"}`; return; }
		// Different port = different origin, so localStorage isn't shared: hand the session over in the URL fragment
		// (fragments are never sent to the server). Management stores it and strips it from the address bar.
		location.href = `${MANAGEMENT_URL}#session=${encodeURIComponent(sessionToken)}&role=${role}&user=${encodeURIComponent(e.target.username.value)}`;
	} catch (err) { toast(err.message, "danger"); }
});
