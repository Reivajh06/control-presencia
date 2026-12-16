package reivajh06.shiftshaper.manager.operators.post;

import reivajh06.shiftshaper.architecture.domain.model.Department;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

public class CreateDepartmentOperator implements EndpointOperator<Void, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;

	public CreateDepartmentOperator(ManagementDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		String departmentName = ctx.pathParams().get("department_name");

		if(database.department(departmentName).isPresent()) {
			throw new EndpointException(HttpStatus.CONFLICT, "Department of name %s already exists".formatted(departmentName));
		}

		Department department = new Department(departmentName);
		database.registerDepartment(department);
		eventBroker.publish(Event.of(EventType.DEPARTMENT_REGISTRATION, department));
		return null;
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}