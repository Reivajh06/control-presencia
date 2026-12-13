package reivajh06.shiftshaper.ports;

public enum EventType {

	EMPLOYEE_REGISTRATION,
	EMPLOYEE_REMOVAL,
	ROL_REGISTRATION,
	ROL_REMOVAL,
	DEPARTMENT_REGISTRATION,
	DEPARTMENT_REMOVAL;

	public String formattedName() {
		return name().toLowerCase();
	}
}
