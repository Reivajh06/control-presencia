package reivajh06.shiftshaper.domain.model;

import java.time.DayOfWeek;
import java.util.List;

public record WorkDay(
		DayOfWeek day,
		List<Shift> shifts
) {

	public WorkDay {
		shifts = List.copyOf(shifts);
	}
}
