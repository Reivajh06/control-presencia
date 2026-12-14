package reivajh06.shiftshaper.manager.operators;

import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.manager.schemas.GetRolesRequest;
import reivajh06.shiftshaper.ports.ManagementDatabase;

public class GetRoles implements EndpointOperator<Void, GetRolesRequest> {

	private final ManagementDatabase database;

	public GetRoles(ManagementDatabase database) {
		this.database = database;
	}

	@Override
	public GetRolesRequest run(EndpointContext ctx, Void input) {
		return new GetRolesRequest(database.roles());
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
