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

public class DeleteDepartment implements EndpointOperator<Void, Void> {

	private final EventBroker eventBroker;
	private final ManagementDatabase database;

	public DeleteDepartment(ManagementDatabase database, EventBroker eventBroker) {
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
