package reivajh06.shiftshaper.manager.operators.post;

import reivajh06.shiftshaper.architecture.domain.model.ClockIn;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.manager.schemas.ClockInRequest;

import java.time.LocalDateTime;
import java.util.UUID;

public class RegisterClockIn implements EndpointOperator<ClockInRequest, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;

	public RegisterClockIn(ManagementDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, ClockInRequest input) {
		UUID employeeId = UUID.fromString(ctx.pathParams().get("employee_id"));

		if(database.employee(employeeId).isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Employee of id %s does not exist".formatted(employeeId));
		}

		ClockIn clockIn = new ClockIn(
				UUID.randomUUID(),
				employeeId,
				input.type(),
				LocalDateTime.now().toString(),
				input.origin()
		);

		database.registerClockIn(clockIn);
		eventBroker.publish(Event.of(EventType.CLOCK_IN, clockIn));
		return null;
	}

	@Override
	public ClockInRequest parseInput(String body) {
		return JsonHandler.deserialize(body, ClockInRequest.class);
	}
}
