package reivajh06.shiftshaper;

import reivajh06.shiftshaper.adapters.sqlite.SqliteRegistrationDatabase;
import reivajh06.shiftshaper.domain.model.RegistrationToken;
import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;
import reivajh06.shiftshaper.ports.Event;
import reivajh06.shiftshaper.ports.EventBroker;
import reivajh06.shiftshaper.ports.EventType;
import reivajh06.shiftshaper.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.RegistrationApi;

import java.time.LocalDateTime;
import java.util.UUID;

public class RegistrationEntrypoint {

	public static void main(String[] args) {
		RegistrationDatabase database = SqliteRegistrationDatabase.connect();
		database.init();

		EventBroker eventBroker = new RabbitMqEventBroker();
		eventBroker.connect();

		RegistrationApi api = new RegistrationApi(database, eventBroker);
		api.start();

		if(database.accountsRegistered() == 0) {
			RegistrationToken token = new RegistrationToken(UUID.randomUUID().toString(), LocalDateTime.now());
			eventBroker.publish(Event.of(EventType.TOKEN_CREATION, token));
			database.registerToken(token);
			System.out.println(token.value());
		}
	}
}
