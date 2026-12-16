package reivajh06.shiftshaper.architecture.domain.model.schedule;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;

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

	public Optional<WorkDay> workDay(DayOfWeek dayOfWeek) {
		return workDays.stream().filter(w -> w.day() == dayOfWeek).findFirst();
	}
}
