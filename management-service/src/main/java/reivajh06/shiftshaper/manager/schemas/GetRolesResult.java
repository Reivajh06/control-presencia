package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.architecture.domain.model.Role;

import java.util.List;

public record GetRolesResult(
		List<Role> roles
) {
}
