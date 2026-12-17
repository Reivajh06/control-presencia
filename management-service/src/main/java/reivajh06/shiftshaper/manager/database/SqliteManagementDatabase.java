package reivajh06.shiftshaper.manager.database;

import reivajh06.shiftshaper.architecture.domain.model.*;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;
import reivajh06.shiftshaper.architecture.domain.model.schedule.ScheduleTemplate;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.infrastructure.exceptions.DatabaseException;
import reivajh06.shiftshaper.infrastructure.sqlite.ResultMapper;
import reivajh06.shiftshaper.infrastructure.sqlite.SqliteDatabase;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class SqliteManagementDatabase extends SqliteDatabase implements ManagementDatabase {

	private static final String DEFAULT_PATH = "temp/management.db";

	public static SqliteManagementDatabase connect(String databasePath) {
		return new SqliteManagementDatabase(databasePath);
	}

	public static SqliteManagementDatabase connect() {
		return new SqliteManagementDatabase(DEFAULT_PATH);
	}

	private SqliteManagementDatabase(String databasePath) {
		super(databasePath);
	}

	@Override
	public void init() {
		execute("PRAGMA foreign_keys = ON;");
		execute(
				"""
				CREATE TABLE IF NOT EXISTS roles (
				    name TEXT PRIMARY KEY NOT NULL COLLATE NOCASE
				);
				""");
		execute(
				"""
				CREATE TABLE IF NOT EXISTS departments (
				    name TEXT PRIMARY KEY NOT NULL COLLATE NOCASE
				);
				""");
		execute(
				"""
				CREATE TABLE IF NOT EXISTS employees (
				    employee_id   TEXT PRIMARY KEY NOT NULL, -- the account id from registration.db, so no foreign key
				    name          TEXT NOT NULL,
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
		execute(
				"""
				CREATE TABLE IF NOT EXISTS clock_ins (
				    clock_in_id   TEXT PRIMARY KEY NOT NULL,
				    employee_id   TEXT NOT NULL,
				    type          TEXT NOT NULL CHECK (type IN ('IN', 'OUT')),
				    timestamp     TEXT NOT NULL, -- set by the server, ISO LocalDateTime
				    origin        TEXT NOT NULL,

				    -- history of deleted employees lives in the datalake
				    FOREIGN KEY (employee_id) REFERENCES employees(employee_id)
				        ON DELETE CASCADE
				);
				""");
		execute("CREATE INDEX IF NOT EXISTS clock_ins_by_employee ON clock_ins (employee_id, timestamp);");
		execute(
				"""
				CREATE TABLE IF NOT EXISTS schedule_templates (
				    name      TEXT PRIMARY KEY NOT NULL COLLATE NOCASE,
				    schedule  TEXT NOT NULL
				);
				""");
	}

	@Override
	public void registerClockIn(ClockIn clockIn) {
		execute(
				"""
				INSERT INTO clock_ins (
				    clock_in_id,
				    employee_id,
				    type,
				    timestamp,
				    origin
				) VALUES (?, ?, ?, ?, ?);
				""",
				List.of(
						clockIn.id().toString(),
						clockIn.employeeId().toString(),
						clockIn.type().name(),
						clockIn.timestamp(),
						clockIn.origin().name()
				));
	}

	@Override
	public void registerEmployee(Employee employee) {
		execute(
				"""
						INSERT INTO employees (
						    employee_id,
						    name,
						    role,
						    department,
						    contract,
						    schedule
						) VALUES (?, ?, ?, ?, ?, ?)
						ON CONFLICT (employee_id) DO UPDATE SET
						    name = excluded.name,
						    role = excluded.role,
						    department = excluded.department,
						    contract = excluded.contract,
						    schedule = excluded.schedule;
				""",
				Arrays.asList(
						employee.id().toString(),
						employee.name(),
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
	public void registerTemplate(ScheduleTemplate template) {
		execute(
				"INSERT INTO schedule_templates (name, schedule) VALUES (?, ?)",
				List.of(template.name(), JsonHandler.serialize(template.schedule()))
				);
	}

	@Override
	public void removeTemplate(String name) {
		execute("DELETE FROM schedule_templates WHERE name = ?", List.of(name));
	}

	@Override
	public Optional<Role> role(String roleName) {
		List<Role> result = execute("SELECT * FROM roles WHERE name = ?", List.of(roleName), toRole());
		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}

	@Override
	public Optional<Department> department(String departmentName) {
		List<Department> result = execute("SELECT * FROM departments WHERE name = ?", List.of(departmentName), toDepartment());
		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}

	@Override
	public Optional<Employee> employee(UUID employeeId) {
		List<Employee> result = execute(
				"""
						SELECT * FROM employees
						WHERE employee_id = ?;
						""",
				List.of(employeeId.toString()),
				toEmployee()
		);

		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}

	@Override
	public Optional<ScheduleTemplate> template(String templateName) {
		List<ScheduleTemplate> result = execute(
				"SELECT * FROM schedule_templates WHERE name = ?",
				List.of(templateName),
				toTemplate()
		);

		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}

	private ResultMapper<ScheduleTemplate> toTemplate() {
		return r -> {
			try {
				return new ScheduleTemplate(
						r.getString("name"),
						JsonHandler.deserialize(r.getString("schedule"), Schedule.class)
				);
			} catch (SQLException e) {
				throw new DatabaseException("Error while mapping template", e);
			}
		};
	}

	private ResultMapper<Employee> toEmployee() {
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
				throw new DatabaseException("Error while retrieving employee", e);
			}
		};
	}

	private ResultMapper<Role> toRole() {
		return r -> {
			try {
				return new Role(
						r.getString("name")
				);
			} catch (SQLException e) {
				throw new DatabaseException("Error while mapping account", e);
			}
		};
	}

	private ResultMapper<Department> toDepartment() {
		return r -> {
			try {
				return new Department(
						r.getString("name")
				);
			} catch (SQLException e) {
				throw new DatabaseException("Error while mapping account", e);
			}
		};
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

	private <R> List<R> tableContent(String tableName, ResultMapper<R> mapper) {
		return execute("SELECT * FROM " + tableName, List.of(), mapper);
	}

	@Override
	public List<Role> roles() {
		return tableContent("roles", toRole());
	}

	@Override
	public List<Department> departments() {
		return tableContent("departments", toDepartment());
	}

	@Override
	public List<Employee> employees() {
		return tableContent("employees", toEmployee());
	}

	@Override
	public List<ClockIn> clockInsOf(UUID employeeId) {
		return execute(
				"""
						SELECT * FROM clock_ins WHERE employee_id = ?
						""",
				List.of(employeeId),
				toClockIn()
		);
	}

	@Override
	public Optional<ClockIn> lastClockInOf(UUID employeeId) {
		List<ClockIn> result = execute(
				"""
						SELECT * FROM clock_ins WHERE employee_id = ?
						ORDER BY timestamp DESC
						LIMIT 1
						""",
				List.of(employeeId),
				toClockIn()
		);
		return result.isEmpty() ?
				Optional.empty()
				: Optional.of(result.getFirst());
	}

	@Override
	public List<ScheduleTemplate> templates() {
		return tableContent("schedule_templates", toTemplate());
	}

	private ResultMapper<ClockIn> toClockIn() {
		return r -> {
			try {
				return new ClockIn(
						UUID.fromString(r.getString("clock_in_id")),
						UUID.fromString(r.getString("employee_id")),
						ClockInType.valueOf(r.getString("type")),
						r.getString("timestamp"),
						Origin.valueOf(r.getString("origin"))
				);
			} catch (SQLException e) {
				throw new DatabaseException("Failed to parse clock ins", e);
			}
		};
	}
}
