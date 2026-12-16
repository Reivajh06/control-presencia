package reivajh06.shiftshaper.registration.operators.post;

import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;

public class LogoutOperator implements EndpointOperator<Void, Void> {

	private final RegistrationDatabase database;
	private final EventBroker eventBroker;

	public LogoutOperator(RegistrationDatabase database, EventBroker eventBroker) {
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
