package reivajh06.shiftshaper.manager.operators.delete;

import reivajh06.shiftshaper.architecture.domain.model.Department;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

public class DeleteDepartmentOperator implements EndpointOperator<Void, Void> {

	private final EventBroker eventBroker;
	private final ManagementDatabase database;

	public DeleteDepartmentOperator(ManagementDatabase database, EventBroker eventBroker) {
		this.eventBroker = eventBroker;
		this.database = database;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		String departmentName = ctx.pathParams().get("department_name");

		if(database.department(departmentName).isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Department of name %s does not exists".formatted(departmentName));
		}

		Department department = new Department(departmentName);
		database.removeDepartment(department);
		eventBroker.publish(Event.of(EventType.DEPARTMENT_REMOVAL, department));
		return null;
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
