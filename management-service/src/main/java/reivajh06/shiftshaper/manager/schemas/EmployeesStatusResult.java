package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.manager.AssistanceStatus;

import java.util.Map;
import java.util.UUID;

public record EmployeesStatusResult(
		Map<UUID, AssistanceStatus> employeesStatus
) {
}
