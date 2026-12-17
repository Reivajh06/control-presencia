package reivajh06.shiftshaper.architecture.events;

import java.util.Locale;

public enum EventType {

	EMPLOYEE_REGISTRATION("employee.registered"),
	EMPLOYEE_REMOVAL("employee.removed"),
	ROLE_REGISTRATION("role.registered"),
	ROLE_REMOVAL("role.removed"),
	DEPARTMENT_REGISTRATION("department.registered"),
	DEPARTMENT_REMOVAL("department.removed"),
	ACCOUNT_REGISTRATION("account.registered"),
	ACCOUNT_REMOVAL("account.removed"),
	TOKEN_CREATION("token.created"),
	TOKEN_REMOVAL("token.removed"),
	LOGIN("account.login"),
	LOGOUT("account.logout"),
	CLOCK_IN("employee.clock_in"),
	TOLERANCE_CHANGED("tolerance.changed"),
	TEMPLATE_REGISTRATION("template.registration"),
	TEMPLATE_REMOVAL("template.removal");

	private final String topic;

	EventType(String topic) {
		this.topic = topic;
	}

	public String topic() {
		return topic;
	}

	public String formattedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
