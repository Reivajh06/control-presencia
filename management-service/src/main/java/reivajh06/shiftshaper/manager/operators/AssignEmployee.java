package reivajh06.shiftshaper.manager.operators;

import reivajh06.shiftshaper.JsonHandler;
import reivajh06.shiftshaper.domain.model.Employee;
import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.http.HttpStatus;
import reivajh06.shiftshaper.manager.schemas.EmployeeCreationRequest;
import reivajh06.shiftshaper.ports.Event;
import reivajh06.shiftshaper.ports.EventBroker;
import reivajh06.shiftshaper.ports.EventType;
import reivajh06.shiftshaper.ports.ManagementDatabase;

import java.util.UUID;

public class AssignEmployee implements EndpointOperator<EmployeeCreationRequest, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;
	private HttpStatus successCode;

	public AssignEmployee(ManagementDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
		successCode = HttpStatus.OK;
	}

	@Override
	public Void run(EndpointContext ctx, EmployeeCreationRequest input) {
		Employee employee = new Employee(
				UUID.fromString(ctx.pathParams().get("account_id")),
				input.name(),
				input.role(),
				input.contract(),
				input.schedule(),
				input.department()
		);

		if(database.employee(employee.id()).isPresent()) successCode = HttpStatus.CREATED;

		database.registerEmployee(employee);
		eventBroker.publish(Event.of(EventType.EMPLOYEE_REGISTRATION, employee));
		return null;
	}

	@Override
	public EmployeeCreationRequest parseInput(String body) {
		return JsonHandler.deserialize(body, EmployeeCreationRequest.class);
	}

	@Override
	public HttpStatus successCode() {
		return successCode;
	}
}
