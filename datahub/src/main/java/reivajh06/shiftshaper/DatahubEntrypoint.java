package reivajh06.shiftshaper;

import reivajh06.shiftshaper.architecture.ports.Datalake;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.datahub.DatahubApi;
import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;
import reivajh06.shiftshaper.infrastructure.datalake.JsonDatalake;

public class DatahubEntrypoint {

	public static void main(String[] args) {
		Datalake datalake = new JsonDatalake("temp/datalake");
		EventBroker eventBroker = new RabbitMqEventBroker();
		eventBroker.connect();

		eventBroker.subscribe("datalake", "#", datalake::publish);

		DatahubApi api = new DatahubApi(datalake);
		api.start();
	}
}
