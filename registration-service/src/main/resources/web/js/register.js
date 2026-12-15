// Registration frontend.
// API contract of RegistrationApi (errors: {error, message} with a 4xx/5xx status):
//   POST /api/registration/account {username, password, registrationToken} -> 200, empty body
//   POST /api/registration/token   (no body) -> {token: {value, createdAt}}  (used by the admin page in management)
//   POST /api/registration/login   {username, password} -> {sessionToken, role}
//   POST /api/registration/logout  Authorization: Bearer <sessionToken>
//   GET  /api/registration/setup   -> {required: boolean, token?: string}  (not implemented yet: a 404 falls back to login)
//        required = no admin exists yet. The backend decides whether to include the token
//        (e.g. only for requests from localhost); if it's absent the page points to the server console.
//        Creating the admin reuses /create: the backend recognises the setup token and assigns ADMIN.
const MANAGEMENT_URL = "/app/"; // nginx serves management's frontend here (see nginx/default.conf)
// ?demo: no backend. Both modules sit at the same depth, so the peer page is reachable by a relative path.
const DEMO = new URLSearchParams(location.search).has("demo");
const DEMO_SETUP = new URLSearchParams(location.search).get("demo") === "setup"; // ?demo=setup shows first-time setup
const DEMO_APP = "../../../../../management-service/src/main/resources/web/index.html";
if (DEMO) document.getElementById("demo-hint").classList.remove("hidden");

const tabs = document.querySelectorAll("[data-tab]");
tabs.forEach(t => t.addEventListener("click", () => showTab(t.dataset.tab)));

function showTab(name) {
	tabs.forEach(t => t.setAttribute("aria-selected", t.dataset.tab === name));
	document.getElementById("login").classList.toggle("hidden", name !== "login");
	document.getElementById("register").classList.toggle("hidden", name !== "register");
}

async function getJson(url) {
	if (DEMO) return { required: DEMO_SETUP, token: DEMO_SETUP ? "SETUP-7F3K-Q9XD-M2PW" : undefined };
	const res = await fetch(url);
	if (!res.ok) throw new Error(`Request failed (${res.status})`);
	return res.json();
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

// ---- first-time setup: no admin yet -> only the setup form is shown ----
const setupForm = document.getElementById("setup");
function showSetup(token) {
	document.querySelector(".tabs").classList.add("hidden");
	document.getElementById("login").classList.add("hidden");
	document.getElementById("register").classList.add("hidden");
	document.getElementById("demo-hint").classList.add("hidden");
	setupForm.classList.remove("hidden");
	if (token) {
		document.getElementById("setup-token").textContent = token;
		document.getElementById("s-token").value = token;
		document.getElementById("setup-token-box").classList.remove("hidden");
		document.getElementById("setup-copy").onclick = () => navigator.clipboard.writeText(token).then(() => toast("Token copied"));
	} else {
		document.getElementById("setup-token-hint").classList.remove("hidden");
	}
}
function leaveSetup() {
	setupForm.classList.add("hidden");
	document.querySelector(".tabs").classList.remove("hidden");
	if (DEMO) document.getElementById("demo-hint").classList.remove("hidden");
	showTab("login");
}
getJson("/api/registration/setup")
	.then(({ required, token }) => required && showSetup(token))
	.catch(() => {}); // endpoint missing or down: fall back to the normal login/register screen

setupForm.addEventListener("submit", async e => {
	e.preventDefault();
	if (setupForm["s-pass2"].value !== setupForm["s-pass"].value) return toast("Passwords do not match", "danger");
	try {
		await post("/api/registration/account", formData(setupForm));
		toast("Administrator created — log in to start inviting your team");
		document.getElementById("l-user").value = setupForm["s-user"].value;
		setupForm.reset();
		leaveSetup();
	} catch (err) { toast(err.message, "danger"); }
});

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
