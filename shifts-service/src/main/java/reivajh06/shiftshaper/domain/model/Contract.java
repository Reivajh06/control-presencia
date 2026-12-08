package reivajh06.shiftshaper.domain.model;

import java.time.LocalDateTime;

public record Contract(
		LocalDateTime start,
		LocalDateTime end,
		int freeDaysAllowance
) {
}
