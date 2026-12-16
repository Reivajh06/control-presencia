package reivajh06.shiftshaper.manager.operators.get;

import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.manager.schemas.GetDepartmentsResult;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

public class GetDepartmentsOperator implements EndpointOperator<Void, GetDepartmentsResult> {

	private final ManagementDatabase database;

	public GetDepartmentsOperator(ManagementDatabase database) {
		this.database = database;
	}


	@Override
	public GetDepartmentsResult run(EndpointContext ctx, Void input) {
		return new GetDepartmentsResult(database.departments());
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
