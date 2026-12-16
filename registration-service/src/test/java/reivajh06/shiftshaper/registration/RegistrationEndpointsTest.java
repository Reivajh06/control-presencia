package reivajh06.shiftshaper.registration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.FakeContext;
import reivajh06.shiftshaper.RecordingBroker;
import reivajh06.shiftshaper.architecture.domain.model.*;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.infrastructure.http.EndpointHandler;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.registration.database.SqliteRegistrationDatabase;
import reivajh06.shiftshaper.registration.operators.delete.DeleteAccountOperator;
import reivajh06.shiftshaper.registration.operators.get.GetAccountsOperator;
import reivajh06.shiftshaper.registration.operators.post.*;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static reivajh06.shiftshaper.infrastructure.http.HttpStatus.*;

class RegistrationEndpointsTest {

	@TempDir Path dir;
	private SqliteRegistrationDatabase db;
	private final RecordingBroker broker = new RecordingBroker();

	@BeforeEach
	void setUp() {
		db = SqliteRegistrationDatabase.connect(dir.resolve("registration.db").toString());
		db.init();
	}

	@AfterEach
	void tearDown() throws Exception {
		db.close();
	}

	// ---------- account creation ----------

	@Test
	void first_account_is_admin_and_later_ones_are_employees() {
		assertNull(createAccount("boss").status);
		assertNull(createAccount("ana").status);
		assertEquals(AccountRole.ADMIN, db.account("boss").orElseThrow().accountRole());
		assertEquals(AccountRole.EMPLOYEE, db.account("ana").orElseThrow().accountRole());
		assertNotEquals("demo1234", db.account("ana").orElseThrow().hashPassword(), "password must be stored hashed");
		assertTrue(broker.types().contains(EventType.ACCOUNT_REGISTRATION));
	}

	@Test
	void a_token_can_only_be_used_once() {
		String token = token();
		assertNull(call(new CreateAccountOperator(db, broker), new FakeContext().body(account("ana", token))).status);
		assertEquals(NOT_FOUND, call(new CreateAccountOperator(db, broker), new FakeContext().body(account("bob", token))).status);
	}

	@Test
	void duplicate_username_is_rejected() {
		createAccount("ana");
		assertEquals(BAD_REQUEST, createAccount("ana").status);
	}

	@Test
	void unknown_or_expired_tokens_are_rejected() {
		assertEquals(NOT_FOUND, call(new CreateAccountOperator(db, broker), new FakeContext().body(account("ana", "made-up"))).status);
		db.registerToken(new RegistrationToken("old", LocalDateTime.now().minusHours(1)));
		assertEquals(FORBIDDEN, call(new CreateAccountOperator(db, broker), new FakeContext().body(account("ana", "old"))).status);
	}

	@Test
	void malformed_or_missing_body_is_a_400() {
		assertEquals(BAD_REQUEST, call(new CreateAccountOperator(db, broker), new FakeContext().body("{not json")).status);
		assertEquals(BAD_REQUEST, call(new CreateAccountOperator(db, broker), new FakeContext()).status);
	}

	// ---------- login / logout ----------

	@Test
	void login_returns_a_session_and_logout_ends_it() {
		createAccount("ana");
		FakeContext login = call(new LoginOperator(db, broker), new FakeContext().body("{\"username\":\"ana\",\"password\":\"demo1234\"}"));
		assertEquals(OK, login.status);
		String session = field(login.response, "sessionToken");
		assertTrue(db.session(session).isPresent());

		assertNull(call(new LogoutOperator(db, broker), new FakeContext().withHeader("Authorization", "Bearer " + session)).status);
		assertTrue(db.session(session).isEmpty());
		assertEquals(NOT_FOUND, call(new LogoutOperator(db, broker), new FakeContext().withHeader("Authorization", "Bearer " + session)).status);
		assertEquals(BAD_REQUEST, call(new LogoutOperator(db, broker), new FakeContext()).status);
	}

	@Test
	void wrong_password_and_unknown_user_get_the_same_answer() {
		createAccount("ana");
		FakeContext wrong = call(new LoginOperator(db, broker), new FakeContext().body("{\"username\":\"ana\",\"password\":\"nope\"}"));
		FakeContext unknown = call(new LoginOperator(db, broker), new FakeContext().body("{\"username\":\"ghost\",\"password\":\"nope\"}"));
		assertEquals(wrong.status, unknown.status);
		assertEquals(wrong.response, unknown.response, "must not reveal which usernames exist");
	}

	@Test
	void login_without_body_is_a_400() {
		assertEquals(BAD_REQUEST, call(new LoginOperator(db, broker), new FakeContext()).status);
	}

	// ---------- listing / deletion ----------

	@Test
	void account_list_never_exposes_password_hashes() {
		createAccount("ana");
		FakeContext ctx = call(new GetAccountsOperator(db), new FakeContext());
		assertTrue(ctx.response.contains("\"username\":\"ana\""));
		assertFalse(ctx.response.contains("hashPassword"), ctx.response);
	}

	@Test
	void deleting_an_account_removes_it_and_publishes_the_fact() {
		createAccount("ana");
		UUID id = db.account("ana").orElseThrow().id();
		assertNull(call(new DeleteAccountOperator(db, broker), new FakeContext().path("account_id", id.toString())).status);
		assertTrue(db.accountById(id).isEmpty());
		assertEquals(EventType.ACCOUNT_REMOVAL, broker.published.getLast().type());
		assertEquals(NOT_FOUND, call(new DeleteAccountOperator(db, broker), new FakeContext().path("account_id", id.toString())).status);
	}

	@Test
	void deleting_with_a_malformed_id_is_a_400() {
		assertEquals(BAD_REQUEST, call(new DeleteAccountOperator(db, broker), new FakeContext().path("account_id", "not-a-uuid")).status);
	}

	// ---------- events from management ----------

	@Test
	void removing_an_employee_in_management_removes_the_account() {
		createAccount("ana");
		Account ana = db.account("ana").orElseThrow();
		new EventHandler(db, broker).setupSubscriptions();
		broker.publish(Event.of(EventType.EMPLOYEE_REMOVAL, new Employee(ana.id(), "Ana", new Role("cook"), null, null, null)));
		assertTrue(db.accountById(ana.id()).isEmpty());
		assertEquals(EventType.ACCOUNT_REMOVAL, broker.published.getLast().type());
	}

	// ---------- more error paths ----------

	@Test
	void generated_tokens_are_stored_and_published() {
		String token = token();
		assertTrue(db.token(token).isPresent());
		assertEquals(EventType.TOKEN_CREATION, broker.published.getLast().type());
	}

	@Test
	void incomplete_account_data_is_a_400() {
		assertEquals(BAD_REQUEST, call(new CreateAccountOperator(db, broker), new FakeContext().body("{\"password\":\"demo1234\",\"registrationToken\":\"%s\"}".formatted(token()))).status, "no username");
		assertEquals(BAD_REQUEST, call(new CreateAccountOperator(db, broker), new FakeContext().body("{\"username\":\"ana\",\"registrationToken\":\"%s\"}".formatted(token()))).status, "no password");
		assertEquals(BAD_REQUEST, call(new CreateAccountOperator(db, broker), new FakeContext().body("{\"username\":\"ana\",\"password\":\"demo1234\"}")).status, "no token");
		assertEquals(0, db.accountsRegistered());
	}

	@Test
	void incomplete_login_data_is_a_400() {
		createAccount("ana");
		assertEquals(BAD_REQUEST, call(new LoginOperator(db, broker), new FakeContext().body("{\"username\":\"ana\"}")).status, "no password");
		assertEquals(BAD_REQUEST, call(new LoginOperator(db, broker), new FakeContext().body("{\"password\":\"demo1234\"}")).status, "no username");
	}

	@Test
	void login_and_logout_are_published() {
		createAccount("ana");
		String session = field(call(new LoginOperator(db, broker), new FakeContext().body("{\"username\":\"ana\",\"password\":\"demo1234\"}")).response, "sessionToken");
		assertEquals(EventType.LOGIN, broker.published.getLast().type());
		call(new LogoutOperator(db, broker), new FakeContext().withHeader("Authorization", "Bearer " + session));
		assertEquals(EventType.LOGOUT, broker.published.getLast().type());
	}

	@Test
	void logout_needs_a_bearer_header() {
		assertEquals(BAD_REQUEST, call(new LogoutOperator(db, broker), new FakeContext().withHeader("Authorization", "Basic abc")).status);
	}

	@Test
	void account_list_shows_every_account_with_its_role() {
		createAccount("boss");
		createAccount("ana");
		String list = call(new GetAccountsOperator(db), new FakeContext()).response;
		assertTrue(list.contains("\"username\":\"boss\"") && list.contains("\"ADMIN\"") && list.contains("\"EMPLOYEE\""), list);
	}

	@Test
	void removing_an_employee_without_account_leaves_other_accounts_alone() {
		createAccount("ana");
		new EventHandler(db, broker).setupSubscriptions();
		assertThrows(RuntimeException.class, () -> broker.publish(Event.of(EventType.EMPLOYEE_REMOVAL,
				new Employee(UUID.randomUUID(), "Ghost", new Role("cook"), null, null, null))));
		assertEquals(1, db.accountsRegistered());
	}

	// ---------- helpers ----------

	private FakeContext createAccount(String username) {
		return call(new CreateAccountOperator(db, broker), new FakeContext().body(account(username, token())));
	}

	private String token() {
		return field(call(new GenerateTokenOperator(db, broker), new FakeContext()).response, "value");
	}

	private static String account(String username, String token) {
		return "{\"username\":\"%s\",\"password\":\"demo1234\",\"registrationToken\":\"%s\"}".formatted(username, token);
	}

	private static String field(String json, String name) {
		return json.replaceAll(".*\"" + name + "\":\"([^\"]+)\".*", "$1");
	}

	private static <I, O> FakeContext call(EndpointOperator<I, O> operator, FakeContext ctx) {
		EndpointHandler.of(operator).handle(ctx);
		return ctx;
	}
}
