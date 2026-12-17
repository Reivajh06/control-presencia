package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.architecture.domain.model.schedule.ScheduleTemplate;

import java.util.List;

public record TemplatesSchema(
		List<ScheduleTemplate> templates
) {
}
