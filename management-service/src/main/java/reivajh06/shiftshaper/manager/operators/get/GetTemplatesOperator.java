package reivajh06.shiftshaper.manager.operators.get;

import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.manager.schemas.TemplatesSchema;

public class GetTemplatesOperator implements EndpointOperator<Void, TemplatesSchema> {

	private final ManagementDatabase database;

	public GetTemplatesOperator(ManagementDatabase database) {
		this.database = database;
	}

	@Override
	public TemplatesSchema run(EndpointContext ctx, Void input) {
		return new TemplatesSchema(database.templates());
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
