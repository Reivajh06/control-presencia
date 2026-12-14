package reivajh06.shiftshaper;

import reivajh06.shiftshaper.adapters.sqlite.SqliteManagementDatabase;
import reivajh06.shiftshaper.manager.ManagementApi;
import reivajh06.shiftshaper.ports.ManagementDatabase;

public class Main {

	public static void main(String[] args) {
		ManagementDatabase database = SqliteManagementDatabase.connect();
		database.init();

		ManagementApi api = new ManagementApi(database);
		api.start();
	}
}
