package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.domain.model.Role;

import java.util.List;

public record GetRolesRequest(
		List<Role> roles
) {
}
