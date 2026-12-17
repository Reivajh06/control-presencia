package reivajh06.shiftshaper.datahub.schemas;

import reivajh06.shiftshaper.architecture.domain.model.ClockIn;

import java.time.LocalDate;
import java.util.List;

public record HistorySchema(
		String employeeId,
		LocalDate from,
		LocalDate to,
		List<ClockIn> records,
		List<DayWorked> daysWorked
) {
}
