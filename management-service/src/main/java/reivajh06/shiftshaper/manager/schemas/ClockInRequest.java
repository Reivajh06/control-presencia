package reivajh06.shiftshaper.manager.schemas;

import java.util.Objects;

import reivajh06.shiftshaper.architecture.domain.model.ClockInType;
import reivajh06.shiftshaper.architecture.domain.model.Origin;

public record ClockInRequest(
		ClockInType type,
		Origin origin
) {
	public ClockInRequest {
		Objects.requireNonNull(type, "type is required");
		Objects.requireNonNull(origin, "origin is required");
	}
}
