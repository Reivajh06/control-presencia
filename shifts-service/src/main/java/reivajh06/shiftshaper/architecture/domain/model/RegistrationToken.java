package reivajh06.shiftshaper.architecture.domain.model;

import java.time.Duration;
import java.time.LocalDateTime;

public record RegistrationToken(
		String value,
		LocalDateTime createdAt
) {

	public static final Duration VALID_DURATION = Duration.ofMinutes(30);

	public boolean isExpired() {
		return Duration.between(createdAt, LocalDateTime.now()).toMinutes() > VALID_DURATION.toMinutes();
	}
}
