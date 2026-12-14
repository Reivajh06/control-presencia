package reivajh06.shiftshaper.registration.operators;

import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointException;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.http.HttpStatus;
import reivajh06.shiftshaper.ports.Event;
import reivajh06.shiftshaper.ports.EventBroker;
import reivajh06.shiftshaper.ports.EventType;
import reivajh06.shiftshaper.ports.RegistrationDatabase;

public class Logout implements EndpointOperator<Void, Void> {

	private final RegistrationDatabase database;
	private final EventBroker eventBroker;

	public Logout(RegistrationDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		String authorization = ctx.header("Authorization");

		if(authorization == null || !authorization.startsWith("Bearer ")) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Authorization header with a Bearer session token is required");
		}

		String token = authorization.substring("Bearer ".length());

		if(database.session(token).isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Session does not exist");
		}

		database.removeSession(token);
		eventBroker.publish(Event.of(EventType.LOGOUT, token));
		return null;
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
