package reivajh06.shiftshaper.domain.model;

import java.time.LocalDateTime;

public record RegistrationToken(
		String value,
		AccountRole accountRole,
		LocalDateTime expiration
) {

	public boolean expired() {
		return LocalDateTime.now().isAfter(expiration);
	}
}
