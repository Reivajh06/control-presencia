package reivajh06.shiftshaper.manager.operators.delete;

import reivajh06.shiftshaper.architecture.domain.model.Employee;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

import java.util.Optional;
import java.util.UUID;

public class DeleteEmployeeOperator implements EndpointOperator<Void, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;

	public DeleteEmployeeOperator(ManagementDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		UUID id = ctx.uuidPathParam("employee_id");

		Optional<Employee> employee = database.employee(id);

		if(employee.isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "The employee's account of id %s was not found".formatted(id.toString()));
		}

		database.removeEmployee(id);
		eventBroker.publish(Event.of(EventType.EMPLOYEE_REMOVAL, employee.get()));
		return null;
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
