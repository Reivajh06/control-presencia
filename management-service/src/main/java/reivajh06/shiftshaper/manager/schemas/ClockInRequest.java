package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.architecture.domain.model.ClockInType;
import reivajh06.shiftshaper.architecture.domain.model.Origin;

public record ClockInRequest(
		ClockInType type,
		Origin origin
) {
}
