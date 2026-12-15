package reivajh06.shiftshaper.architecture.domain.model.schedule;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

public final class Shift {

	public static Shift continuous(TimeSlot timeSlot) {
		return new Shift(timeSlot);
	}

	public static Shift split(TimeSlot firstTime, TimeSlot secondTime) {
		return new Shift(firstTime, secondTime);
	}

	private final List<TimeSlot> timeSlots;

	private Shift(List<TimeSlot> timeSlots) {
		this.timeSlots = timeSlots;
	}

	private Shift(TimeSlot... timeSlots) {
		this(Arrays.stream(timeSlots).toList());
	}

	public List<TimeSlot> timeSlots() {
		return timeSlots;
	}

	public long workedHours() {
		return timeSlots.stream()
				.map(TimeSlot::duration)
				.reduce(Duration.ZERO, Duration::plus)
				.toHours();
	}
}
