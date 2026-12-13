package reivajh06.shiftshaper;

import reivajh06.shiftshaper.domain.model.Account;
import reivajh06.shiftshaper.domain.model.Employee;
import reivajh06.shiftshaper.domain.model.Role;
import reivajh06.shiftshaper.ports.AccountDatabase;
import reivajh06.shiftshaper.ports.EmployeeDatabase;
import reivajh06.shiftshaper.ports.Event;
import reivajh06.shiftshaper.ports.EventBroker;
import reivajh06.shiftshaper.ports.EventType;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public class ShiftShaper {

	private static EmployeeDatabase employeeDatabase;
	private static AccountDatabase accountDatabase;
	private static EventBroker eventBroker;

	public static void employeeDatabaseUsed(EmployeeDatabase databaseImplementation) {
		employeeDatabase = databaseImplementation;
	}

	public static void accountDatabaseUsed(AccountDatabase databaseImplementation) {
		accountDatabase = databaseImplementation;
	}

	public static void eventBrokerUsed(EventBroker eventBrokerImplementation) {
		eventBroker = eventBrokerImplementation;
	}

	public static void subscribe(String subscriber, String topic, Consumer<Event> handler) {
		eventBroker.subscribe(subscriber, topic, handler);
	}

	public static void registerAccount(Account account) {
		accountDatabase.registerAccount(account);
		eventBroker.publish(Event.of(EventType.ACCOUNT_REGISTRATION, account.employeeId()));
	}

	public static void removeAccount(UUID employeeId) {
		accountDatabase.removeAccount(employeeId);
		eventBroker.publish(Event.of(EventType.ACCOUNT_REMOVAL, employeeId));
	}

	public static Optional<Account> account(String username) {
		return accountDatabase.account(username);
	}

	public static void registerEmployee(Employee employee) {
		employeeDatabase.registerEmployee(employee);
		eventBroker.publish(Event.of(EventType.EMPLOYEE_REGISTRATION, employee));
	}

	public static void removeEmployee(UUID employeeId) {
		employeeDatabase.removeEmployee(employeeId);
		eventBroker.publish(Event.of(EventType.EMPLOYEE_REMOVAL, employeeId));
	}

	public static Optional<Employee> employee(UUID employeeId) {
		return employeeDatabase.employee(employeeId);
	}

	public static boolean existsEmployee(Employee employee) {
		return employeeDatabase.existsEmployee(employee);
	}

	public static void registerRole(Role role) {
		employeeDatabase.registerRole(role);
		eventBroker.publish(Event.of(EventType.ROLE_REGISTRATION, role));
	}

	public static void removeRole(Role role) {
		employeeDatabase.removeRole(role);
		eventBroker.publish(Event.of(EventType.ROLE_REMOVAL, role));
	}

	public static boolean roleExists(Role role) {
		return employeeDatabase.roleExists(role);
	}
}
