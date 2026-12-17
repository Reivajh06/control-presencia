package reivajh06.shiftshaper.architecture.domain.services;

import reivajh06.shiftshaper.architecture.domain.model.ShiftIncident;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public class ShiftEvaluator {

	private final Duration tolerance;

	public ShiftEvaluator(Duration tolerance) {
		this.tolerance = tolerance;
	}

	public List<ShiftIncident> incidentsOf(Schedule schedule, LocalDateTime in, LocalDateTime out) {
		List<ShiftIncident> incidents = new ArrayList<>();

		Optional<Slot> slot = slotOf(schedule, in);

		if(slot.isEmpty()) {
			incidents.add(ShiftIncident.OUT_OF_SCHEDULE);

		} else {
			if(in.isAfter(slot.get().start().plus(tolerance))) incidents.add(ShiftIncident.LATE);
			if(out != null && leftEarly(slot.get().end(), out)) incidents.add(ShiftIncident.EARLY_LEAVE);
		}

		if(out == null) incidents.add(ShiftIncident.NO_CHECKOUT);

		return incidents;
	}

	public boolean leftEarly(LocalDateTime shiftEnd, LocalDateTime out) {
		return out.isBefore(shiftEnd.minus(tolerance));
	}

	private Optional<Slot> slotOf(Schedule schedule, LocalDateTime in) {
		return slotsAround(schedule, in.toLocalDate()).stream()
				.filter(s -> !in.isBefore(s.start().minus(tolerance)) && !in.isAfter(s.end()))
				.min(Comparator.comparing(s -> Duration.between(s.start(), in).abs()));
	}

	public List<Slot> slotsAround(Schedule schedule, LocalDate day) {
		return Stream.of(day.minusDays(1), day, day.plusDays(1))
				.flatMap(date -> schedule.workDay(date.getDayOfWeek()).stream()
						.flatMap(workDay -> workDay.shifts().stream())
						.flatMap(shift -> shift.timeSlots().stream())
						.map(timeSlot -> {
							LocalDateTime start = date.atTime(timeSlot.start());
							return new Slot(start, start.plus(timeSlot.duration()));
						}))
				.sorted(Comparator.comparing(Slot::start))
				.toList();
	}

	public record Slot(LocalDateTime start, LocalDateTime end) {
	}
}
