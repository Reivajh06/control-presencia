package reivajh06.shiftshaper.manager.operators.post;

import reivajh06.shiftshaper.architecture.domain.model.Role;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

import java.util.Locale;

public class CreateRoleOperator implements EndpointOperator<Void, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;

	public CreateRoleOperator(ManagementDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		String roleName = ctx.pathParams().get("role_name");

		if(database.role(roleName.toLowerCase(Locale.ROOT)).isPresent()) {
			throw new EndpointException(HttpStatus.CONFLICT, "Role of name %s already exists".formatted(roleName));
		}

		Role role = new Role(roleName);
		database.registerRole(role);
		eventBroker.publish(Event.of(EventType.ROLE_REGISTRATION, role));
		return null;
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
