package reivajh06.shiftshaper;

import reivajh06.shiftshaper.architecture.domain.services.ArgumentsHandler;
import reivajh06.shiftshaper.registration.EventHandler;
import reivajh06.shiftshaper.registration.database.SqliteRegistrationDatabase;
import reivajh06.shiftshaper.architecture.domain.model.RegistrationToken;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;
import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;
import reivajh06.shiftshaper.registration.RegistrationApi;

import java.time.LocalDateTime;
import java.util.UUID;

public class RegistrationEntrypoint {

	public static void main(String[] args) throws Exception {
		ArgumentsHandler arguments = new ArgumentsHandler(args);
		int port = arguments.argsPresentAt(0) ? arguments.argToInt(0) : RegistrationApi.DEFAULT_PORT;

		RegistrationDatabase database = arguments.argsPresentAt(1) ?
				SqliteRegistrationDatabase.connect(arguments.arg(1))
				: SqliteRegistrationDatabase.connect();
		database.init();

		EventBroker eventBroker = arguments.argsPresentAt(2) ?
				new RabbitMqEventBroker(arguments.argToInt(2))
				: new RabbitMqEventBroker();
		eventBroker.connect();

		RegistrationApi api = new RegistrationApi(port, database, eventBroker);
		try {
			api.start();

		} catch(RuntimeException e) {
			eventBroker.close();
			throw e;
		}

		if(database.accountsRegistered() == 0) {
			RegistrationToken token = new RegistrationToken(UUID.randomUUID().toString(), LocalDateTime.now());
			eventBroker.publish(Event.of(EventType.TOKEN_CREATION, token));
			database.registerToken(token);
			System.out.println(token.value());
		}

		EventHandler eventHandler = new EventHandler(database, eventBroker);
		eventHandler.setupSubscriptions();
	}
}
