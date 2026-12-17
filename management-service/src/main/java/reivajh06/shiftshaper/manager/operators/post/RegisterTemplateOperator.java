package reivajh06.shiftshaper.manager.operators.post;

import reivajh06.shiftshaper.architecture.domain.model.schedule.ScheduleTemplate;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.manager.schemas.ScheduleTemplateRequest;

public class RegisterTemplateOperator implements EndpointOperator<ScheduleTemplateRequest, Void> {

	private final EventBroker eventBroker;
	private final ManagementDatabase database;

	public RegisterTemplateOperator(ManagementDatabase database, EventBroker eventBroker) {
		this.eventBroker = eventBroker;
		this.database = database;
	}

	@Override
	public Void run(EndpointContext ctx, ScheduleTemplateRequest input) {
		if(input == null) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Endpoint request must have a body!");
		}

		if(input.name() == null || input.name().isEmpty()) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "A schedule template must have a name!");
		}

		if(input.schedule() == null) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Schedule template details must be specified!");
		}

		if(database.template(input.name()).isPresent()) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Template of name %s already exists!".formatted(input.name()));
		}

		if(input.schedule().workDays().isEmpty()) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Schedule template contains no days worked!");
		}

		ScheduleTemplate template = new ScheduleTemplate(input.name(), input.schedule());
		database.registerTemplate(template);
		eventBroker.publish(Event.of(EventType.TEMPLATE_REGISTRATION, template));
		return null;
	}

	@Override
	public ScheduleTemplateRequest parseInput(String body) {
		return JsonHandler.deserialize(body, ScheduleTemplateRequest.class);
	}
}
