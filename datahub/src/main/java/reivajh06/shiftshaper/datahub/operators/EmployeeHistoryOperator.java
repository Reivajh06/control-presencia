package reivajh06.shiftshaper.datahub.operators;

import reivajh06.shiftshaper.architecture.domain.model.ClockIn;
import reivajh06.shiftshaper.architecture.domain.model.ClockInType;
import reivajh06.shiftshaper.architecture.domain.model.Employee;
import reivajh06.shiftshaper.architecture.domain.model.ShiftIncident;
import reivajh06.shiftshaper.architecture.domain.services.ShiftEvaluator;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.Datalake;
import reivajh06.shiftshaper.datahub.schemas.DayWorked;
import reivajh06.shiftshaper.datahub.schemas.HistorySchema;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class EmployeeHistoryOperator implements EndpointOperator<Void, HistorySchema> {

	private static final Duration DEFAULT_TOLERANCE = Duration.ofMinutes(10);

	private final Datalake datalake;

	public EmployeeHistoryOperator(Datalake datalake) {
		this.datalake = datalake;
	}

	@Override
	public HistorySchema run(EndpointContext ctx, Void unused) {
		UUID employeeId = ctx.uuidPathParam("employeeId");

		List<String> fromQuery = ctx.queryParams().get("from");
		List<String> toQuery = ctx.queryParams().get("to");

		LocalDate from = parseLocalDate("from", fromQuery);
		LocalDate to = parseLocalDate("to", toQuery);

		validateDateFilters(from, to);

		List<ClockIn> employeeClockIns = datalake.readEvents(EventType.CLOCK_IN).stream()
				.map(e -> e.contentAs(ClockIn.class))
				.filter(c -> c.employeeId().equals(employeeId))
				.sorted(Comparator.comparing(c -> LocalDateTime.parse(c.timestamp())))
				.toList();

		List<WorkedShift> shifts = applyDateFilters(shiftsOf(employeeClockIns), from, to);

		List<ClockIn> records = shifts.stream()
				.flatMap(WorkedShift::clockIns)
				.toList();

		return new HistorySchema(employeeId.toString(), from, to, records, daysWorked(shifts, employeeId));
	}

	private void validateDateFilters(LocalDate from, LocalDate to) {
		if(from != null && to != null && from.isAfter(to)) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Date filter from %s is after date filter to %s".formatted(from.toString(), to.toString()));
		}
	}

	private List<WorkedShift> shiftsOf(List<ClockIn> clockIns) {
		List<WorkedShift> shifts = new ArrayList<>();
		ClockIn openIn = null;

		for(ClockIn clockIn : clockIns) {
			if(clockIn.type() == ClockInType.IN) {
				if(openIn != null) shifts.add(new WorkedShift(openIn, null));

				openIn = clockIn;
				continue;
			}

			if(openIn == null) continue;

			shifts.add(new WorkedShift(openIn, clockIn));
			openIn = null;
		}

		if(openIn != null) shifts.add(new WorkedShift(openIn, null));

		return shifts;
	}

	private List<WorkedShift> applyDateFilters(List<WorkedShift> shifts, LocalDate from, LocalDate to) {
		return shifts.stream()
				.filter(s -> from == null || !s.day().isBefore(from))
				.filter(s -> to == null || !s.day().isAfter(to))
				.toList();
	}

	private List<DayWorked> daysWorked(List<WorkedShift> shifts, UUID employeeId) {
		List<Event> registrations = datalake.readEvents(EventType.EMPLOYEE_REGISTRATION).stream()
				.filter(e -> e.contentAs(Employee.class).id().equals(employeeId))
				.toList();

		List<Event> toleranceChanges = datalake.readEvents(EventType.TOLERANCE_CHANGED);

		Map<LocalDate, List<WorkedShift>> shiftsByDay = shifts.stream()
				.collect(Collectors.groupingBy(WorkedShift::day, TreeMap::new, Collectors.toList()));

		return shiftsByDay.entrySet().stream()
				.map(e -> new DayWorked(
						e.getKey(),
						e.getValue().stream().map(WorkedShift::hoursWorked).reduce(Duration.ZERO, Duration::plus),
						e.getValue().stream()
								.flatMap(shift -> incidentsOf(shift, registrations, toleranceChanges).stream())
								.distinct()
								.toList()
				))
				.toList();
	}

	private List<ShiftIncident> incidentsOf(WorkedShift shift, List<Event> registrations, List<Event> toleranceChanges) {
		LocalDateTime in = LocalDateTime.parse(shift.in().timestamp());
		LocalDateTime out = shift.out() == null ? null : LocalDateTime.parse(shift.out().timestamp());

		Optional<Event> registration = latestBefore(registrations, in);

		if(registration.isEmpty()) return List.of();

		Duration tolerance = latestBefore(toleranceChanges, in)
				.map(e -> e.contentAs(Duration.class))
				.orElse(DEFAULT_TOLERANCE);

		return new ShiftEvaluator(tolerance).incidentsOf(registration.get().contentAs(Employee.class).schedule(), in, out);
	}

	private static Optional<Event> latestBefore(List<Event> events, LocalDateTime moment) {
		return events.stream()
				.filter(e -> !LocalDateTime.parse(e.timestamp()).isAfter(moment))
				.max(Comparator.comparing(e -> LocalDateTime.parse(e.timestamp())));
	}

	@Override
	public Void parseInput(String s) {
		return null;
	}

	private LocalDate parseLocalDate(String queryName, List<String> query) {
		try {
			return (query == null || query.isEmpty()) ?
					null
					: LocalDate.parse(query.getFirst());

		} catch(DateTimeParseException e) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Specified query %s has an invalid format".formatted(queryName));
		}
	}

	private record WorkedShift(ClockIn in, ClockIn out) {

		LocalDate day() {
			return LocalDateTime.parse(in.timestamp()).toLocalDate();
		}

		Duration hoursWorked() {
			return out == null ?
					Duration.ZERO
					: Duration.between(LocalDateTime.parse(in.timestamp()), LocalDateTime.parse(out.timestamp()));
		}

		Stream<ClockIn> clockIns() {
			return out == null ? Stream.of(in) : Stream.of(in, out);
		}
	}
}
