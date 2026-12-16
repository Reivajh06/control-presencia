package reivajh06.shiftshaper.manager.operators.get;

import reivajh06.shiftshaper.architecture.domain.model.ClockIn;
import reivajh06.shiftshaper.architecture.domain.model.ClockInType;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.manager.schemas.EmployeeAssistanceResult;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public class GetEmployeeAssistance implements EndpointOperator<Void, EmployeeAssistanceResult> {

	private final ManagementDatabase database;

	public GetEmployeeAssistance(ManagementDatabase database) {
		this.database = database;
	}

	@Override
	public EmployeeAssistanceResult run(EndpointContext ctx, Void input) {
		UUID employeeId = UUID.fromString(ctx.pathParams().get("employee_id"));

		if(database.employee(employeeId).isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Employee of id %s does not exist".formatted(employeeId.toString()));
		}

		Optional<ClockIn> lastClockIn = database.lastClockInOf(employeeId);

		return lastClockIn.map(clockIn -> new EmployeeAssistanceResult(
				clockIn.type() == ClockInType.IN,
				LocalDateTime.parse(clockIn.timestamp())
		)).orElseGet(() -> new EmployeeAssistanceResult(false, null));

	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
