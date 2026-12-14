package reivajh06.shiftshaper.manager.operators;

import reivajh06.shiftshaper.domain.model.Role;
import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointException;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.http.HttpStatus;
import reivajh06.shiftshaper.ports.Event;
import reivajh06.shiftshaper.ports.EventBroker;
import reivajh06.shiftshaper.ports.EventType;
import reivajh06.shiftshaper.ports.ManagementDatabase;

public class CreateRole implements EndpointOperator<Void, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;

	public CreateRole(ManagementDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		String roleName = ctx.pathParams().get("role_name");

		if(database.role(roleName).isPresent()) {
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
