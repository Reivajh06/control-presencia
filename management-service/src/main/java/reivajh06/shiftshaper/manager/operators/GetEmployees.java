package reivajh06.shiftshaper.manager.operators;

import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.manager.schemas.GetEmployeesResult;
import reivajh06.shiftshaper.ports.ManagementDatabase;

public class GetEmployees implements EndpointOperator<Void, GetEmployeesResult> {

	private final ManagementDatabase database;

	public GetEmployees(ManagementDatabase database) {
		this.database = database;
	}

	@Override
	public GetEmployeesResult run(EndpointContext ctx, Void input) {
		return new GetEmployeesResult(database.employees());
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
