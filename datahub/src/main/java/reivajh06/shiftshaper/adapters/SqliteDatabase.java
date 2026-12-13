package reivajh06.shiftshaper.adapters;

import reivajh06.shiftshaper.DatabaseException;
import reivajh06.shiftshaper.JsonHandler;
import reivajh06.shiftshaper.domain.model.*;
import reivajh06.shiftshaper.domain.model.schedule.Schedule;
import reivajh06.shiftshaper.ports.EmployeeDatabase;

import java.io.File;
import java.io.IOException;
import java.sql.*;
import java.util.*;

public class SqliteDatabase implements EmployeeDatabase {

	public static SqliteDatabase connect(String databasePath) {
		File file = new File(databasePath);
		file.getAbsoluteFile().getParentFile().mkdirs();

		try {
			file.createNewFile();

		} catch (IOException e) {
			throw new DatabaseException("Error while creating database file of path %s".formatted(databasePath), e);
		}

		return new SqliteDatabase(databasePath);
	}

	private static final String JDBC_TAG = "jdbc:sqlite:";

	private final String databasePath;
	private final Connection connection;

	private SqliteDatabase(String databasePath) {
		this.databasePath = databasePath;

		try {
			connection = DriverManager.getConnection(JDBC_TAG + databasePath);

		} catch (SQLException e) {
			throw new DatabaseException("Connection with database of path %s has failed".formatted(databasePath), e);
		}
	}

	private <R> List<R> execute(String sentence, List<Object> params, ResultMapper<R> mapper) {
		try(Statement statement = createStatement(sentence, params, connection)) {

			if(statement instanceof PreparedStatement) ((PreparedStatement) statement).execute();
			else statement.execute(sentence);

			return mapper == null ?
					List.of()
					: getStatementResult(mapper, statement);

		} catch (SQLException e) {
			throw new DatabaseException("Error while executing sql sentence %s. The sentence may be malformed or have corrupted values".formatted(sentence), e);
		}
	}

	private void execute(String sentence) {
		execute(sentence, List.of(), null);
	}

	private void execute(String sentence, List<Object> params) {
		execute(sentence, params, null);
	}

	private <R> List<R> getStatementResult(ResultMapper<R> mapper, Statement statement) throws SQLException {
		try(ResultSet resultsPointer = statement.getResultSet()) {
			List<R> resultsList = new ArrayList<>();

			while(resultsPointer != null && resultsPointer.next()) {
				resultsList.add((R) mapper.map(resultsPointer));
			}
			return resultsList;
		}
	}

	private <R> Statement createStatement(String sentence, List<Object> params, Connection connection) throws SQLException {
		if(params.isEmpty()) return connection.createStatement();

		PreparedStatement statement = connection.prepareStatement(sentence);
		for(int i = 0; i < params.size(); i++) {
			statement.setObject(i + 1, params.get(i));
		}

		return statement;
	}

	private static ResultMapper<Employee> toEmployee(UUID employeeId) {
		return r -> {
			try {
				String departmentName = r.getString("department");
				return new Employee(
						UUID.fromString(r.getString("employee_id")),
						r.getString("name"),
						new Role(r.getString("role")),
						JsonHandler.deserialize(r.getString("contract"), Contract.class),
						JsonHandler.deserialize(r.getString("schedule"), Schedule.class),
						departmentName == null ? null : new Department(departmentName)
				);

			} catch (SQLException e) {
				throw new DatabaseException("Error while retrieving employee of id %s".formatted(employeeId), e);
			}
		};
	}

	@Override
	public void init() {
		execute("PRAGMA foreign_keys = ON;");
		execute(
				"""	
				CREATE TABLE IF NOT EXISTS roles (
				    name TEXT PRIMARY KEY NOT NULL
				);
				""");
		execute(
				"""
				CREATE TABLE IF NOT EXISTS departments (
				    name TEXT PRIMARY KEY NOT NULL
				);
				""");
		execute(
				"""
				CREATE TABLE IF NOT EXISTS employees (
				    employee_id   TEXT PRIMARY KEY NOT NULL,
				    name          TEXT NOT NULL,
				    username      TEXT NOT NULL UNIQUE,
				    hash_password TEXT NOT NULL,
				    account_role  TEXT NOT NULL CHECK (
				        account_role IN ('ADMIN', 'EMPLOYEE')
				    ),
				    role          TEXT NOT NULL,
				    department    TEXT,
				    contract      TEXT NOT NULL,
				    schedule      TEXT NOT NULL,
				
				    FOREIGN KEY (role) REFERENCES roles(name)
				        ON DELETE RESTRICT
				        ON UPDATE CASCADE,
				    FOREIGN KEY (department) REFERENCES departments(name)
				        ON DELETE SET NULL
				        ON UPDATE CASCADE
				);
				""");
	}

	@Override
	public void registerEmployee(Account account, Employee employee) {
		execute(
				"""
						INSERT INTO employees (
						    employee_id,
						    name,
						    username,
						    hash_password,
						    account_role,
						    role,
						    department,
						    contract,
						    schedule
						) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?);
				""",
				Arrays.asList(
						employee.id().toString(),
						employee.name(),
						account.username(),
						account.hashPassword().toString(),
						account.accountRole().toString(),
						employee.role().name(),
						employee.department() == null ? null : employee.department().name(),
						JsonHandler.serialize(employee.contract()),
						JsonHandler.serialize(employee.schedule())
				));
	}

	@Override
	public void removeEmployee(UUID employeeId) {
		execute("DELETE FROM employees WHERE employee_id = ?", List.of(employeeId.toString()));
	}

	@Override
	public Optional<Employee> employee(UUID employeeId) {
		List<Employee> result = execute(
				"""
						SELECT * FROM employees
						WHERE employee_id = ?;
						""",
				List.of(employeeId.toString()),
				toEmployee(employeeId)
		);

		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}

	@Override
	public boolean existsEmployee(Employee employee) {
		return execute(
				"""
						SELECT EXISTS (
						    SELECT 1 FROM employees
						    WHERE employee_id = ?
						);
				""",
				List.of(employee.id().toString()), r -> {
					try {
						return r.getBoolean(1);
					} catch (SQLException e) {
						throw new RuntimeException(e);
					}
				}
		)
				.getFirst();
	}

	@Override
	public void registerRole(Role role) {
		execute(
				"""
						INSERT INTO roles (name)
						VALUES (?);
				""",
				List.of(role.name()));
	}

	@Override
	public void removeRole(Role role) {
		execute(
				"""
						DELETE FROM roles
						WHERE name = ?;
				""",
				List.of(role.name())
		);
	}

	@Override
	public boolean roleExists(Role role) {
		return execute(
				"""
						SELECT EXISTS (
						    SELECT 1 FROM roles
						    WHERE name = ?
						);
				""",
				List.of(role.name()), r -> {
					try {
						return r.getBoolean(1);
					} catch (SQLException e) {
						throw new DatabaseException("Error while checking role %s existence".formatted(role.name()), e);
					}
				}).getFirst();
	}

	@Override
	public void registerDepartment(Department department) {
		execute(
				"""
						INSERT INTO departments (name)
						VALUES (?);
				""",
				List.of(department.name()));
	}

	@Override
	public void removeDepartment(Department department) {
		execute(
				"""
						DELETE FROM departments
						WHERE name = ?;
				""",
				List.of(department.name())
		);
	}

	@Override
	public boolean departmentExists(Department department) {
		return execute(
				"""
						SELECT EXISTS (
						    SELECT 1 FROM departments
						    WHERE name = ?
						);
				""",
				List.of(department.name()), r -> {
					try {
						return r.getBoolean(1);
					} catch (SQLException e) {
						throw new DatabaseException("Error while checking department %s existence".formatted(department.name()), e);
					}
				}).getFirst();
	}

	@Override
	public void close() throws Exception {
		connection.close();
	}
}
