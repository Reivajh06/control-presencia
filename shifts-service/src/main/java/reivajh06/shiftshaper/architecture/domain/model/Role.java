package reivajh06.shiftshaper.architecture.domain.model;

public record Role(
		String name
) {
	public Role {
		name = name.toLowerCase();
	}
}
