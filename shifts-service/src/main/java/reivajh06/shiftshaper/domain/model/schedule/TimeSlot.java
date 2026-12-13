package reivajh06.shiftshaper.domain.model.schedule;

import java.time.Duration;
import java.time.LocalTime;

public record TimeSlot(
		LocalTime start,
		Duration duration
) {

	public LocalTime end() {
		return start.plus(duration);
	}
}
