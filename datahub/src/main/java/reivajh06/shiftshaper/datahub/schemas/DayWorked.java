package reivajh06.shiftshaper.datahub.schemas;

import reivajh06.shiftshaper.architecture.domain.model.ShiftIncident;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

public record DayWorked(
		LocalDate day,
		Duration hoursWorked,
		List<ShiftIncident> incidents
) {
}
