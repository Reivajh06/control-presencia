package reivajh06.shiftshaper.manager.operators.get;

import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.manager.AssistanceTolerance;
import reivajh06.shiftshaper.manager.schemas.AssistanceToleranceResult;

public class GetAssistanceToleranceOperator implements EndpointOperator<Void, AssistanceToleranceResult> {

	private final AssistanceTolerance tolerance;

	public GetAssistanceToleranceOperator(AssistanceTolerance tolerance) {
		this.tolerance = tolerance;
	}

	@Override
	public AssistanceToleranceResult run(EndpointContext ctx, Void input) {
		return new AssistanceToleranceResult(tolerance.tolerance().toMinutes());
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
