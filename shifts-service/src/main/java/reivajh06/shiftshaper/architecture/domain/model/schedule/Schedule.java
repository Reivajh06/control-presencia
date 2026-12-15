package reivajh06.shiftshaper.architecture.domain.model.schedule;

import java.time.DayOfWeek;
import java.util.List;

public record Schedule(
		List<WorkDay> workDays
) {

	public Schedule {
		workDays = List.copyOf(workDays);
	}

	public List<DayOfWeek> daysWorked() {
		return workDays.stream()
				.map(WorkDay::day)
				.toList();
	}

	public long hoursWeeklyWorked() {
		return workDays.stream()
				.flatMap(w -> w.shifts().stream())
				.mapToLong(Shift::workedHours)
				.sum();
	}
}
