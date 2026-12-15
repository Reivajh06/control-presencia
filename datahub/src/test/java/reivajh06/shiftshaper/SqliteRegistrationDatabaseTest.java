package reivajh06.shiftshaper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.adapters.sqlite.SqliteRegistrationDatabase;
import reivajh06.shiftshaper.architecture.domain.model.Account;
import reivajh06.shiftshaper.architecture.domain.model.AccountRole;
import reivajh06.shiftshaper.architecture.domain.model.Session;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SqliteRegistrationDatabaseTest {

	@TempDir
	Path dir;

	@Test
	void sessionIsStoredRemovedAndCascadedWithItsAccount() throws Exception {
		try(SqliteRegistrationDatabase database = SqliteRegistrationDatabase.connect(dir.resolve("registration.db").toString())) {
			database.init();

			Account account = new Account(UUID.randomUUID(), "laura", "hash", AccountRole.ADMIN);
			database.registerAccount(account);

			Session session = new Session("token-1", account.id(), account.username(), account.accountRole());
			database.registerSession(session);
			assertEquals(session, database.session("token-1").orElseThrow());

			database.removeSession("token-1");
			assertTrue(database.session("token-1").isEmpty());

			database.registerSession(session);
			database.removeAccount(account.id());
			assertTrue(database.session("token-1").isEmpty());
		}
	}
}
