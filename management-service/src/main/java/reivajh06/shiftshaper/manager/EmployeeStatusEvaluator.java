package reivajh06.shiftshaper.manager;

import reivajh06.shiftshaper.architecture.domain.model.ClockIn;
import reivajh06.shiftshaper.architecture.domain.model.ClockInType;
import reivajh06.shiftshaper.architecture.domain.model.Employee;
import reivajh06.shiftshaper.architecture.domain.services.ShiftEvaluator;
import reivajh06.shiftshaper.architecture.domain.services.ShiftEvaluator.Slot;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static reivajh06.shiftshaper.manager.AssistanceStatus.*;

public class EmployeeStatusEvaluator {

	private final ManagementDatabase database;
	private final AssistanceTolerance tolerance;
	private final Clock clock;

	public EmployeeStatusEvaluator(ManagementDatabase database, AssistanceTolerance tolerance) {
		this(database, tolerance, Clock.systemDefaultZone());
	}

	public EmployeeStatusEvaluator(ManagementDatabase database, AssistanceTolerance tolerance, Clock clock) {
		this.database = database;
		this.tolerance = tolerance;
		this.clock = clock;
	}

	public Map<UUID, AssistanceStatus> evaluate(List<Employee> employees) {
		return employees.stream().collect(Collectors.toMap(Employee::id, this::statusOf));
	}

	public AssistanceStatus statusOf(Employee employee) {
		LocalDateTime now = LocalDateTime.now(clock);
		Duration tol = tolerance.tolerance();
		Optional<ClockIn> last = database.lastClockInOf(employee.id());
		boolean in = last.map(c -> c.type() == ClockInType.IN).orElse(false);
		LocalDateTime lastAt = last.map(c -> LocalDateTime.parse(c.timestamp())).orElse(LocalDateTime.MIN);
		ShiftEvaluator shiftEvaluator = new ShiftEvaluator(tol);
		List<Slot> slots = shiftEvaluator.slotsAround(employee.schedule(), now.toLocalDate());

		Optional<Slot> near = slots.stream()
				.filter(s -> !now.isBefore(s.start().minus(tol)) && !now.isAfter(s.end().plus(tol)))
				.findFirst();
		if (near.isPresent()) return duringShift(shiftEvaluator, near.get(), now, tol, in, lastAt);

		Optional<Slot> endedToday = slots.stream()
				.filter(s -> s.end().isBefore(now) && s.end().toLocalDate().equals(now.toLocalDate()))
				.reduce((first, second) -> second);
		if (endedToday.isPresent()) return afterShift(shiftEvaluator, endedToday.get(), tol, in, lastAt);

		return in ? PRESENT : OFF;
	}

	private AssistanceStatus duringShift(ShiftEvaluator shiftEvaluator, Slot shift, LocalDateTime now, Duration tol, boolean in, LocalDateTime lastAt) {
		if(in) return lastAt.isAfter(shift.start().plus(tol)) ? LATE : PRESENT;
		if(!lastAt.isBefore(shift.start().minus(tol))) return shiftEvaluator.leftEarly(shift.end(), lastAt) ? LEFT_EARLY : DONE;
		return now.isAfter(shift.start().plus(tol)) ? ABSENT : UPCOMING;
	}

	private AssistanceStatus afterShift(ShiftEvaluator shiftEvaluator, Slot shift, Duration tol, boolean in, LocalDateTime lastAt) {
		if (in) return CHECKOUT_PENDING;
		if (lastAt.isBefore(shift.start().minus(tol))) return ABSENT;
		return shiftEvaluator.leftEarly(shift.end(), lastAt) ? LEFT_EARLY : DONE;
	}

}
