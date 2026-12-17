package reivajh06.shiftshaper.manager.operators.delete;

import reivajh06.shiftshaper.architecture.domain.model.schedule.ScheduleTemplate;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;

import java.util.Optional;

public class DeleteTemplateOperator implements EndpointOperator<Void, Void> {

	private final ManagementDatabase database;
	private final EventBroker eventBroker;

	public DeleteTemplateOperator(ManagementDatabase database, EventBroker eventBroker) {
		this.database = database;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, Void input) {
		String templateName = ctx.pathParams().get("template_name");

		if(templateName == null || templateName.isEmpty()) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Template name must be specified!");
		}

		Optional<ScheduleTemplate> template = database.template(templateName);

		if(template.isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Template of name %s not found!".formatted(templateName));
		}

		database.removeTemplate(templateName);
		eventBroker.publish(Event.of(EventType.TEMPLATE_REMOVAL, template.get()));
		return null;
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
