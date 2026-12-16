package reivajh06.shiftshaper.manager.operators.get;

import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.manager.schemas.GetEmployeesResult;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

public class GetEmployeesOperator implements EndpointOperator<Void, GetEmployeesResult> {

	private final ManagementDatabase database;

	public GetEmployeesOperator(ManagementDatabase database) {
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
