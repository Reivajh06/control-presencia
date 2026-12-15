package reivajh06.shiftshaper.manager.operators.get;

import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.manager.schemas.GetRolesResult;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

public class GetRoles implements EndpointOperator<Void, GetRolesResult> {

	private final ManagementDatabase database;

	public GetRoles(ManagementDatabase database) {
		this.database = database;
	}

	@Override
	public GetRolesResult run(EndpointContext ctx, Void input) {
		return new GetRolesResult(database.roles());
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
