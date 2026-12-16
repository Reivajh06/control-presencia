package reivajh06.shiftshaper.manager.schemas;

import java.time.LocalDateTime;

public record EmployeeAssistanceResult(
		boolean checkedIn,
		LocalDateTime since
) {
}
