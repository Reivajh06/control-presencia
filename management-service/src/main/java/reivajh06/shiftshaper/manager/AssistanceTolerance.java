package reivajh06.shiftshaper.manager;

import java.time.Duration;

public class AssistanceTolerance {

	private static final Duration BASE_TOLERANCE = Duration.ofMinutes(10);

	private volatile Duration tolerance;

	public AssistanceTolerance() {
		tolerance = BASE_TOLERANCE;
	}

	public AssistanceTolerance(Duration tolerance) {
		this.tolerance = tolerance;
	}

	public Duration tolerance() {
		return tolerance;
	}

	public void setTolerance(Duration newTolerance) {
		tolerance = newTolerance;
	}
}
