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

public class DeleteRole implements EndpointOperator<Void, Void> {

	private final EventBroker eventBroker;
	private final ManagementDatabase database;

	public DeleteRole(ManagementDatabase database, EventBroker eventBroker) {
		this.eventBroker = eventBroker;
		this.database = database;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		String roleName = ctx.pathParams().get("role_name");

		if(database.role(roleName).isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Role of name %s does not exists".formatted(roleName));
		}

		Role role = new Role(roleName);
		database.removeRole(role);
		eventBroker.publish(Event.of(EventType.ROLE_REMOVAL, role));
		return null;
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
