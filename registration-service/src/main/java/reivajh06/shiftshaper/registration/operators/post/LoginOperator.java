package reivajh06.shiftshaper.registration.operators.post;

import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.infrastructure.ShaEncoder;
import reivajh06.shiftshaper.architecture.domain.model.Account;
import reivajh06.shiftshaper.architecture.domain.model.Session;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.schemas.LoginRequest;
import reivajh06.shiftshaper.registration.schemas.LoginResult;

import java.util.Optional;
import java.util.UUID;

public class LoginOperator implements EndpointOperator<LoginRequest, LoginResult> {

	private final RegistrationDatabase database;
	private final EventBroker eventBroker;

	public LoginOperator(RegistrationDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public LoginResult run(EndpointContext ctx, LoginRequest input) {
		if(input == null) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "There is no information sent about this log in");
		}

		Optional<Account> account = database.account(input.username());

		if(account.isEmpty() || !account.get().hashPassword().equals(ShaEncoder.encode(input.password()))) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Either username or password are incorrect".formatted(input.username()));
		}


		Session session = new Session(
				UUID.randomUUID().toString(),
				account.get().id(),
				account.get().username(),
				account.get().accountRole()
		);
		database.registerSession(session);
		eventBroker.publish(Event.of(EventType.LOGIN, session));

		return new LoginResult(session.token(), session.role());
	}

	@Override
	public LoginRequest parseInput(String body) {
		return JsonHandler.deserialize(body, LoginRequest.class);
	}
}
