package reivajh06.shiftshaper.manager.operators;

import reivajh06.shiftshaper.domain.model.Department;
import reivajh06.shiftshaper.domain.model.Role;
import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointException;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.http.HttpStatus;
import reivajh06.shiftshaper.ports.Event;
import reivajh06.shiftshaper.ports.EventBroker;
import reivajh06.shiftshaper.ports.EventType;
import reivajh06.shiftshaper.ports.ManagementDatabase;

public class CreateDepartment implements EndpointOperator<Void, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;

	public CreateDepartment(ManagementDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		String departmentName = ctx.pathParams().get("department_name");

		if(database.department(departmentName).isPresent()) {
			throw new EndpointException(HttpStatus.CONFLICT, "Role of name %s already exists".formatted(departmentName));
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