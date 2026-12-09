package reivajh06.shiftshaper;

public enum RequestType {

	EMPLOYEE_REGISTER("employee.register"),
	EMPLOYEE_REMOVE("employee.remove"),
	EMPLOYEE_EXISTS("employee.exists"),
	ROLE_REGISTER("role.register"),
	ROLE_REMOVE("role.remove"),
	ROLE_EXISTS("role.exists");

	final String routingKey;

	RequestType(String routingKey) {
		this.routingKey = routingKey;
	}

	public String routingKey() {
		return routingKey;
	}
}
