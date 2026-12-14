package reivajh06.shiftshaper.adapters.sqlite;

import reivajh06.shiftshaper.DatabaseException;
import reivajh06.shiftshaper.domain.model.Account;
import reivajh06.shiftshaper.domain.model.AccountRole;
import reivajh06.shiftshaper.domain.model.RegistrationToken;
import reivajh06.shiftshaper.ports.RegistrationDatabase;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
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

	private static ResultMapper<Account> toAccount(String username) {
		return r -> {
			try {
				return new Account(
						UUID.fromString(r.getString("employee_id")),
						r.getString("username"),
						r.getString("hash_password"),
						AccountRole.valueOf(r.getString("account_role"))
				);

			} catch (SQLException e) {
				throw new DatabaseException("Error while retrieving account of username %s".formatted(username), e);
			}
		};
	}

	@Override
	public void init() {
		execute(
				"""
				CREATE TABLE IF NOT EXISTS accounts (
				    employee_id   TEXT PRIMARY KEY NOT NULL,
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
	}

	@Override
	public void registerAccount(Account account) {
		execute(
				"""
						INSERT INTO accounts (
						    employee_id,
						    username,
						    hash_password,
						    account_role
						) VALUES (?, ?, ?, ?);
				""",
				List.of(
						account.employeeId().toString(),
						account.username(),
						account.hashPassword(),
						account.accountRole().toString()
				));

	}

	@Override
	public void removeAccount(UUID employeeId) {
		execute("DELETE FROM accounts WHERE employee_id = ?", List.of(employeeId.toString()));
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
				toAccount(username)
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
}
