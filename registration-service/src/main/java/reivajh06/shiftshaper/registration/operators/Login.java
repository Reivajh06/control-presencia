package reivajh06.shiftshaper.registration.operators;

import reivajh06.shiftshaper.JsonHandler;
import reivajh06.shiftshaper.ShaEncoder;
import reivajh06.shiftshaper.domain.model.Account;
import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointException;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.http.HttpStatus;
import reivajh06.shiftshaper.ports.Event;
import reivajh06.shiftshaper.ports.EventBroker;
import reivajh06.shiftshaper.ports.EventType;
import reivajh06.shiftshaper.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.schemas.LoginRequest;

import java.util.Optional;

public class Login implements EndpointOperator<LoginRequest, Void> {

	private final RegistrationDatabase database;
	private final EventBroker eventBroker;

	public Login(RegistrationDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, LoginRequest input) {
		Optional<Account> account = database.account(input.username());

		if(account.isEmpty() || !account.get().hashPassword().equals(ShaEncoder.encode(input.password()))) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Account of username %s does not exists".formatted(input.username()));
		}

		ctx.sessionAttribute("username", account.get().username());
		eventBroker.publish(Event.of(EventType.LOGIN, input));

		return null;
	}

	@Override
	public LoginRequest parseInput(String body) {
		return JsonHandler.deserialize(body, LoginRequest.class);
	}
}
