package reivajh06.shiftshaper.manager.operators.delete;

import reivajh06.shiftshaper.architecture.domain.model.Employee;
import reivajh06.shiftshaper.architecture.domain.model.Role;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

import java.util.List;

public class DeleteRoleOperator implements EndpointOperator<Void, Void> {

	private final EventBroker eventBroker;
	private final ManagementDatabase database;

	public DeleteRoleOperator(ManagementDatabase database, EventBroker eventBroker) {
		this.eventBroker = eventBroker;
		this.database = database;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		String roleName = ctx.pathParams().get("role_name");

		if(database.role(roleName).isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Role of name %s does not exists".formatted(roleName));
		}

		List<Role> rolesInUse = database.employees().stream()
				.map(Employee::role)
				.distinct()
				.toList();

		Role role = new Role(roleName);

		if(rolesInUse.contains(role)) {
			throw new EndpointException(HttpStatus.CONFLICT, "Specified role %s is currently in use. Unassign employees first".formatted(roleName));
		}

		database.removeRole(role);
		eventBroker.publish(Event.of(EventType.ROLE_REMOVAL, role));
		return null;
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
