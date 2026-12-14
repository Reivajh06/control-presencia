package reivajh06.shiftshaper;

import reivajh06.shiftshaper.adapters.sqlite.SqliteRegistrationDatabase;
import reivajh06.shiftshaper.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.RegistrationApi;

public class Main {

	public static void main(String[] args) {
		RegistrationDatabase database = SqliteRegistrationDatabase.connect();
		database.init();

		RegistrationApi api = new RegistrationApi(database);
		api.start();
	}
}
