package reivajh06.shiftshaper.registration.database;

import reivajh06.shiftshaper.infrastructure.exceptions.DatabaseException;
import reivajh06.shiftshaper.architecture.domain.model.Account;
import reivajh06.shiftshaper.architecture.domain.model.AccountRole;
import reivajh06.shiftshaper.architecture.domain.model.RegistrationToken;
import reivajh06.shiftshaper.architecture.domain.model.Session;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;
import reivajh06.shiftshaper.infrastructure.sqlite.ResultMapper;
import reivajh06.shiftshaper.infrastructure.sqlite.SqliteDatabase;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public class SqliteRegistrationDatabase extends SqliteDatabase implements RegistrationDatabase {

	private static final String DEFAULT_PATH = "temp/registration.db";

	public static SqliteRegistrationDatabase connect() {
		return new SqliteRegistrationDatabase(DEFAULT_PATH);
	}

	public static SqliteRegistrationDatabase connect(String databasePath) {
		return new SqliteRegistrationDatabase(databasePath);
	}

	private SqliteRegistrationDatabase(String databasePath) {
		super(databasePath);
	}

	private ResultMapper<Account> toAccount() {
		return r -> {
			try {
				return new Account(
						UUID.fromString(r.getString("account_id")),
						r.getString("username"),
						r.getString("hash_password"),
						AccountRole.valueOf(r.getString("account_role").toUpperCase(Locale.ROOT))
				);
			} catch (SQLException e) {
				throw new DatabaseException("Error while mapping account", e);
			}
		};
	}

	@Override
	public void init() {
		execute("PRAGMA foreign_keys = ON;");
		execute(
				"""
				CREATE TABLE IF NOT EXISTS accounts (
				    account_id    TEXT PRIMARY KEY NOT NULL,
				    username      TEXT NOT NULL UNIQUE,
				    hash_password TEXT NOT NULL,
				    account_role  TEXT NOT NULL CHECK (
				        account_role IN ('ADMIN', 'EMPLOYEE')
				    )
				);
				""");
		execute(
				"""
				CREATE TABLE IF NOT EXISTS tokens (
				    token      TEXT PRIMARY KEY NOT NULL,
				    created_at TEXT NOT NULL
				);
				""");
		execute(
				"""
				CREATE TABLE IF NOT EXISTS sessions (
				    token        TEXT PRIMARY KEY NOT NULL,
				    account_id   TEXT NOT NULL,
				    username     TEXT NOT NULL,
				    account_role TEXT NOT NULL,

				    FOREIGN KEY (account_id) REFERENCES accounts(account_id)
				        ON DELETE CASCADE
				);
				""");
	}

	@Override
	public List<Account> accounts() {
		return execute(
				"SELECT * FROM accounts",
				List.of(),
				toAccount()
		);
	}

	@Override
	public void registerAccount(Account account) {
		execute(
				"""
						INSERT INTO accounts (
						    account_id,
						    username,
						    hash_password,
						    account_role
						) VALUES (?, ?, ?, ?);
				""",
				List.of(
						account.id().toString(),
						account.username(),
						account.hashPassword(),
						account.accountRole().toString()
				));

	}

	@Override
	public void removeAccount(UUID accountId) {
		execute("DELETE FROM accounts WHERE account_id = ?", List.of(accountId.toString()));
	}

	@Override
	public int accountsRegistered() {
		return execute("SELECT COUNT(*) FROM accounts;", List.of(), r -> {
			try {
				return r.getInt(1);
			} catch (SQLException e) {
				throw new DatabaseException("Error while counting registered accounts", e);
			}
		}).getFirst();
	}

	@Override
	public void registerToken(RegistrationToken token) {
		execute(
				"""
						INSERT INTO tokens (
						    token,
						    created_at
						) VALUES (?, ?);
				""",
				List.of(
						token.value(),
						token.createdAt().toString()
				));
	}

	@Override
	public void removeToken(String token) {
		execute("DELETE FROM tokens WHERE token = ?", List.of(token));
	}

	@Override
	public Optional<Account> account(String username) {
		List<Account> result = execute(
				"""
						SELECT * FROM accounts
						WHERE username = ?;
						""",
				List.of(username),
				toAccount()
		);

		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}

	@Override
	public Optional<Account> accountById(UUID accountId) {
		List<Account> result = execute(
				"""
						SELECT * FROM accounts
						WHERE account_id = ?;
						""",
				List.of(accountId),
				toAccount()
		);

		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}

	@Override
	public Optional<RegistrationToken> token(String token) {
		List<RegistrationToken> result = execute(
				"""
						SELECT * FROM tokens
						WHERE token = ?;
						""",
				List.of(token),
				r -> {
					try {
						return new RegistrationToken(
								r.getString("token"),
								LocalDateTime.parse(r.getString("created_at"))
						);
					} catch (SQLException e) {
						throw new DatabaseException("Error while retrieving token %s".formatted(token), e);
					}
				}
		);

		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}

	@Override
	public void registerSession(Session session) {
		execute(
				"""
						INSERT INTO sessions (
						    token,
						    account_id,
						    username,
						    account_role
						) VALUES (?, ?, ?, ?);
				""",
				List.of(
						session.token(),
						session.accountId().toString(),
						session.username(),
						session.role().toString()
				));
	}

	@Override
	public void removeSession(String token) {
		execute("DELETE FROM sessions WHERE token = ?", List.of(token));
	}

	@Override
	public Optional<Session> session(String token) {
		List<Session> result = execute(
				"""
						SELECT * FROM sessions
						WHERE token = ?;
						""",
				List.of(token),
				r -> {
					try {
						return new Session(
								r.getString("token"),
								UUID.fromString(r.getString("account_id")),
								r.getString("username"),
								AccountRole.valueOf(r.getString("account_role"))
						);
					} catch (SQLException e) {
						throw new DatabaseException("Error while retrieving session %s".formatted(token), e);
					}
				}
		);

		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}
}
