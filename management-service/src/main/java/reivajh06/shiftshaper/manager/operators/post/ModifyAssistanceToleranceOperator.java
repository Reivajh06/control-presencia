package reivajh06.shiftshaper.manager.operators.post;

import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.manager.AssistanceTolerance;
import reivajh06.shiftshaper.manager.schemas.AssistanceToleranceRequest;

import java.time.Duration;

public class ModifyAssistanceToleranceOperator implements EndpointOperator<AssistanceToleranceRequest, Void> {

	private final AssistanceTolerance tolerance;
	private final EventBroker eventBroker;

	public ModifyAssistanceToleranceOperator(EventBroker eventBroker, AssistanceTolerance tolerance) {
		this.eventBroker = eventBroker;
		this.tolerance = tolerance;
	}

	@Override
	public Void run(EndpointContext ctx, AssistanceToleranceRequest input) {
		if(input.toleranceMinutes() <= 0) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "The specified assistance tolerance in minutes %s has an invalid format".formatted(input.toleranceMinutes()));
		}

		Duration newTolerance = Duration.ofMinutes(input.toleranceMinutes());
		tolerance.setTolerance(newTolerance);
		eventBroker.publish(Event.of(EventType.TOLERANCE_CHANGED, newTolerance));
		return null;
	}

	@Override
	public AssistanceToleranceRequest parseInput(String body) {
		return JsonHandler.deserialize(body, AssistanceToleranceRequest.class);
	}
}
