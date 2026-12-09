package reivajh06.shiftshaper.domain.model;

public record Role(
		String name
) {
	public Role {
		name = name.toLowerCase();
	}
}
