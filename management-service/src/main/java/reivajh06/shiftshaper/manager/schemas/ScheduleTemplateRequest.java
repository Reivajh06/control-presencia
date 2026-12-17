package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;

public record ScheduleTemplateRequest(
		String name,
		Schedule schedule
) {
}
