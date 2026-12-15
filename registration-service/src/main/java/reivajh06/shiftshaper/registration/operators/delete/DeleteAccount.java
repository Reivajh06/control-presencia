package reivajh06.shiftshaper.registration.operators.delete;

import reivajh06.shiftshaper.architecture.domain.model.Account;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;

import java.util.UUID;

public class DeleteAccount implements EndpointOperator<Void, Void> {

	private final RegistrationDatabase database;
	private final EventBroker eventBroker;

	public DeleteAccount(RegistrationDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		UUID accountId = UUID.fromString(ctx.pathParams().get("account_id"));

		if(database.accountById(accountId).isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Account of id %s was not found".formatted(accountId));
		}

		Account account = database.accountById(accountId).get();
		database.removeAccount(accountId);
		eventBroker.publish(Event.of(EventType.ACCOUNT_REMOVAL, account));
		return null;
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
