package reivajh06.shiftshaper.manager.operators.post;

import reivajh06.shiftshaper.architecture.domain.model.ClockIn;
import reivajh06.shiftshaper.architecture.domain.model.ClockInType;
import reivajh06.shiftshaper.architecture.domain.model.Contract;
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
import reivajh06.shiftshaper.manager.schemas.ClockInRequest;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public class RegisterClockInOperator implements EndpointOperator<ClockInRequest, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;
	private final Clock clock;

	public RegisterClockInOperator(ManagementDatabase database, EventBroker eventBroker, Clock clock) {
		this.database = database;
		this.eventBroker = eventBroker;
		this.clock = clock;
	}

	@Override
	public Void run(EndpointContext ctx, ClockInRequest input) {
		UUID employeeId = ctx.uuidPathParam("employee_id");

		Optional<Employee> employee = database.employee(employeeId);

		validateClockInDetails(input);

		if(employee.isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Employee of id %s does not exist".formatted(employeeId));
		}

		if(employee.get().schedule() == null || employee.get().schedule().daysWorked().isEmpty()) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Employee of id %s has an empty schedule!".formatted(employeeId));
		}

		Optional<ClockIn> lastClockIn = database.lastClockInOf(employeeId);

		if(lastClockIn.isPresent() && lastClockIn.get().type() == input.type()) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Last clock-in of employee of id %s is the same as the specified one %s".formatted(employeeId.toString(), input.type()));
		}

		if(lastClockIn.isEmpty() && input.type() == ClockInType.OUT) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Cannot clock out if you have not clock in first!");
		}

		LocalDateTime currentLocalDateTime = LocalDateTime.now(clock);

		if(invalidClockIn(employee.get().contract(), currentLocalDateTime)) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Cannot clock in outside contract boundaries");
		}

		ClockIn clockIn = new ClockIn(
				UUID.randomUUID(),
				employeeId,
				input.type(),
				currentLocalDateTime.toString(),
				input.origin()
		);

		database.registerClockIn(clockIn);
		eventBroker.publish(Event.of(EventType.CLOCK_IN, clockIn));
		return null;
	}

	private boolean invalidClockIn(Contract contract, LocalDateTime currentLocalDateTime) {
		return contract.start().isAfter(currentLocalDateTime) || contract.end().isBefore(currentLocalDateTime);
	}

	private void validateClockInDetails(ClockInRequest input) {
		if(input == null) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Missing clock-in request details");
		}
	}

	@Override
	public ClockInRequest parseInput(String body) {
		return JsonHandler.deserialize(body, ClockInRequest.class);
	}
}
