package reivajh06.shiftshaper.manager.operators.post;

import reivajh06.shiftshaper.architecture.domain.model.Employee;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.manager.schemas.EmployeeCreationRequest;

public class AssignEmployeeOperator implements EndpointOperator<EmployeeCreationRequest, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;
	private HttpStatus successCode;

	public AssignEmployeeOperator(ManagementDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
		successCode = HttpStatus.OK;
	}

	@Override
	public Void run(EndpointContext ctx, EmployeeCreationRequest input) {
		validateEmployeeCreationDetails(input);

		Employee employee = new Employee(
				ctx.uuidPathParam("account_id"),
				input.name(),
				database.role(input.role().name()).orElseThrow(),
				input.contract(),
				input.schedule(),
				input.department() == null ? null : database.department(input.department().name()).orElseThrow()
		);

		if(database.employee(employee.id()).isPresent()) successCode = HttpStatus.CREATED;

		database.registerEmployee(employee);
		eventBroker.publish(Event.of(EventType.EMPLOYEE_REGISTRATION, employee));
		return null;
	}

	private void validateEmployeeCreationDetails(EmployeeCreationRequest input) {
		if(input == null) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Missing employee creation details");
		}

		if(input.name().isEmpty()) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Employee has no name!");
		}

		if(database.role(input.role().name()).isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Specified role %s does not exist".formatted(input.role().name()));
		}

		if(input.department() != null && database.department(input.department().name()).isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Specified department %s does not exist".formatted(input.department().name()));
		}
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
