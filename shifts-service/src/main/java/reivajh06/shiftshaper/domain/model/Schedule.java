package reivajh06.shiftshaper.domain.model;

import java.time.DayOfWeek;
import java.time.Duration;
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

	public Duration hoursWeeklyWorked() {
		return workDays.stream()
				.flatMap(w -> w.shifts().stream())
				.map(Shift::duration)
				.reduce(Duration.ZERO, Duration::plus);
	}
}
