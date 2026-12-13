package reivajh06.shiftshaper;

import reivajh06.shiftshaper.adapters.JsonDatalake;
import reivajh06.shiftshaper.eventbroker.RabbitMqEventBroker;
import reivajh06.shiftshaper.ports.Datalake;

public class Main {

	public static void main(String[] args) {
		Datalake datalake = new JsonDatalake("data/datalake");

	}
}
