package reivajh06.shiftshaper.adapters;

import reivajh06.shiftshaper.DatabaseException;
import reivajh06.shiftshaper.domain.model.Account;
import reivajh06.shiftshaper.domain.model.AccountRole;
import reivajh06.shiftshaper.ports.AccountDatabase;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class SqliteAccountDatabase extends SqliteDatabase implements AccountDatabase {

	public static SqliteAccountDatabase connect(String databasePath) {
		return new SqliteAccountDatabase(databasePath);
	}

	private SqliteAccountDatabase(String databasePath) {
		super(databasePath);
	}

	private static ResultMapper<Account> toAccount(String username) {
		return r -> {
			try {
				return new Account(
						UUID.fromString(r.getString("employee_id")),
						r.getString("username"),
						UUID.fromString(r.getString("hash_password")),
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
						account.hashPassword().toString(),
						account.accountRole().toString()
				));
	}

	@Override
	public void removeAccount(UUID employeeId) {
		execute("DELETE FROM accounts WHERE employee_id = ?", List.of(employeeId.toString()));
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
}
