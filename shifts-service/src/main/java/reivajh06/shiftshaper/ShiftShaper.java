package reivajh06.shiftshaper;

import reivajh06.shiftshaper.domain.model.Account;
import reivajh06.shiftshaper.domain.model.Employee;
import reivajh06.shiftshaper.domain.model.Role;
import reivajh06.shiftshaper.ports.Datalake;
import reivajh06.shiftshaper.ports.EmployeeDatabase;
import reivajh06.shiftshaper.ports.Event;
import reivajh06.shiftshaper.ports.EventType;

import java.util.Optional;
import java.util.UUID;

public class ShiftShaper {

	private static EmployeeDatabase database;
	private static Datalake datalake;

	public static void databaseUsed(EmployeeDatabase databaseImplementation) {
		database = databaseImplementation;
	}

	public static void datalakeUsed(Datalake datalakeImplementation) {
		datalake = datalakeImplementation;
	}

	public static void registerEmployee(Account account, Employee employee) {
		database.registerEmployee(account, employee);
		datalake.publish(Event.of(EventType.ACCOUNT_REGISTRATION, account));
		datalake.publish(Event.of(EventType.EMPLOYEE_REGISTRATION, employee));
	}

	public static void removeEmployee(UUID employeeId) {
		database.removeEmployee(employeeId);
		datalake.publish(Event.of(EventType.EMPLOYEE_REMOVAL, employeeId));
	}

	public static Optional<Employee> employee(UUID employeeId) {
		return database.employee(employeeId);
	}

	public static boolean existsEmployee(Employee employee) {
		return database.existsEmployee(employee);
	}

	public static void registerRole(Role role) {
		database.registerRole(role);
		datalake.publish(Event.of(EventType.ROLE_REGISTRATION, role));
	}

	public static void removeRole(Role role) {
		database.removeRole(role);
		datalake.publish(Event.of(EventType.ROLE_REMOVAL, role));
	}

	public static boolean roleExists(Role role) {
		return database.roleExists(role);
	}
}
