package reivajh06.shiftshaper.architecture.domain.model;

import java.util.Locale;

public record Role(
		String name
) {
	public Role {
		name = name.toLowerCase(Locale.ROOT);
	}
}
