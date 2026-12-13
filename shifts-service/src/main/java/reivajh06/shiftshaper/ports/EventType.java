package reivajh06.shiftshaper.ports;

public enum EventType {

	EMPLOYEE_REGISTRATION,
	EMPLOYEE_REMOVAL,
	ROLE_REGISTRATION,
	ROLE_REMOVAL,
	DEPARTMENT_REGISTRATION,
	DEPARTMENT_REMOVAL,
	ACCOUNT_REGISTRATION,
	ACCOUNT_REMOVAL;

	public String formattedName() {
		return name().toLowerCase();
	}
}
