package reivajh06.shiftshaper.registration;

import reivajh06.shiftshaper.architecture.domain.model.Account;
import reivajh06.shiftshaper.architecture.domain.model.Employee;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;

import java.util.Optional;
import java.util.UUID;

public class EventHandler {

	private final RegistrationDatabase database;
	private final EventBroker eventBroker;

	public EventHandler(RegistrationDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	public void setupSubscriptions() {
		eventBroker.subscribe("registration", EventType.EMPLOYEE_REMOVAL.topic(), this::removeAccount);
	}

	private void removeAccount(Event event) {
		UUID id = event.contentAs(Employee.class).id();

		Optional<Account> account = database.accountById(id);

		if (account.isEmpty()) {
			throw new RuntimeException("Account of id %s does not exist".formatted(id));
		}

		database.removeAccount(id);
		eventBroker.publish(Event.of(EventType.ACCOUNT_REMOVAL, account.get()));
	}
}
