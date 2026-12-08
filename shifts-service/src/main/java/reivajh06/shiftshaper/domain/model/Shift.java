package reivajh06.shiftshaper.domain.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

public record Shift(
		LocalDateTime start,
		LocalDateTime end
) {
	public Shift {
		Objects.requireNonNull(start);
		Objects.requireNonNull(end);

		if(start.isAfter(end)) throw new IllegalArgumentException("Start time cannot be after end time");
	}

	public Duration duration() {
		return Duration.between(start, end);
	}
}
