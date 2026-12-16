package reivajh06.shiftshaper.registration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.architecture.domain.model.Account;
import reivajh06.shiftshaper.architecture.domain.model.AccountRole;
import reivajh06.shiftshaper.architecture.domain.model.RegistrationToken;
import reivajh06.shiftshaper.architecture.domain.model.Session;
import reivajh06.shiftshaper.registration.database.SqliteRegistrationDatabase;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SqliteRegistrationDatabaseTest {

	@TempDir Path dir;

	private SqliteRegistrationDatabase open() {
		SqliteRegistrationDatabase db = SqliteRegistrationDatabase.connect(dir.resolve("registration.db").toString());
		db.init();
		return db;
	}

	@Test
	void accounts_are_found_by_username_and_id_and_removed() throws Exception {
		try (SqliteRegistrationDatabase db = open()) {
			Account ana = new Account(UUID.randomUUID(), "ana", "hash", AccountRole.EMPLOYEE);
			db.registerAccount(ana);
			assertEquals(1, db.accountsRegistered());
			assertEquals(ana, db.account("ana").orElseThrow());
			assertEquals(ana, db.accountById(ana.id()).orElseThrow());
			db.removeAccount(ana.id());
			assertTrue(db.account("ana").isEmpty());
			assertEquals(0, db.accountsRegistered());
		}
	}

	@Test
	void tokens_and_sessions_can_be_registered_and_removed() throws Exception {
		try (SqliteRegistrationDatabase db = open()) {
			RegistrationToken token = new RegistrationToken("tok", LocalDateTime.now().withNano(0));
			db.registerToken(token);
			assertEquals(token, db.token("tok").orElseThrow());
			db.removeToken("tok");
			assertTrue(db.token("tok").isEmpty());

			Account ana = new Account(UUID.randomUUID(), "ana", "hash", AccountRole.EMPLOYEE);
			db.registerAccount(ana);
			Session session = new Session("sess", ana.id(), "ana", AccountRole.EMPLOYEE);
			db.registerSession(session);
			assertEquals(session, db.session("sess").orElseThrow());
			db.removeSession("sess");
			assertTrue(db.session("sess").isEmpty());
		}
	}

	@Test
	void sessions_need_an_account_and_die_with_it() throws Exception {
		try (SqliteRegistrationDatabase db = open()) {
			assertThrows(RuntimeException.class, () -> db.registerSession(new Session("orphan", UUID.randomUUID(), "ghost", AccountRole.EMPLOYEE)));
			Account ana = new Account(UUID.randomUUID(), "ana", "hash", AccountRole.EMPLOYEE);
			db.registerAccount(ana);
			db.registerSession(new Session("sess", ana.id(), "ana", AccountRole.EMPLOYEE));
			db.removeAccount(ana.id());
			assertTrue(db.session("sess").isEmpty(), "deleting an account must log it out");
		}
	}

	@Test
	void data_survives_a_restart() throws Exception {
		Account boss = new Account(UUID.randomUUID(), "boss", "hash", AccountRole.ADMIN);
		try (SqliteRegistrationDatabase db = open()) {
			db.registerAccount(boss);
		}
		try (SqliteRegistrationDatabase reopened = open()) {
			assertEquals(boss, reopened.account("boss").orElseThrow());
		}
	}
}
