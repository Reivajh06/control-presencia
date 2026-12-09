package reivajh06.shiftshaper;

import reivajh06.shiftshaper.manager.ManagementApi;

public class Main {

	public static void main(String[] args) {
		ManagementApi managementApi;

		if(args.length != 1) managementApi = new ManagementApi();

		else managementApi = parseAndAssignPort(args[0]);

		managementApi.start();
	}

	private static ManagementApi parseAndAssignPort(String arg) {
		ManagementApi managementApi;
		try {
			managementApi = new ManagementApi(Integer.parseInt(arg));

		} catch(NumberFormatException e) {
			throw new IllegalArgumentException("specified port %s for Management server configuration has an invalid format".formatted(arg));
		}
		return managementApi;
	}
}
