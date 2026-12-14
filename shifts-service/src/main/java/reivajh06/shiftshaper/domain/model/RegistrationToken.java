package reivajh06.shiftshaper.domain.model;

import java.time.LocalDateTime;

public record RegistrationToken(
		String value,
		LocalDateTime createdAt
) {
}
