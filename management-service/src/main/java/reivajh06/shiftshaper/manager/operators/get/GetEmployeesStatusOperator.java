package reivajh06.shiftshaper.manager.operators.get;

import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.manager.AssistanceTolerance;
import reivajh06.shiftshaper.manager.EmployeeStatusEvaluator;
import reivajh06.shiftshaper.manager.schemas.EmployeesStatusResult;

public class GetEmployeesStatusOperator implements EndpointOperator<Void, EmployeesStatusResult> {

	private final ManagementDatabase database;
	private final AssistanceTolerance tolerance;

	public GetEmployeesStatusOperator(ManagementDatabase database, AssistanceTolerance tolerance) {
		this.database = database;
		this.tolerance = tolerance;
	}

	@Override
	public EmployeesStatusResult run(EndpointContext ctx, Void input) {
		EmployeeStatusEvaluator employeeStatusEvaluator = new EmployeeStatusEvaluator(database, tolerance);
		return new EmployeesStatusResult(employeeStatusEvaluator.evaluate(database.employees()));
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
