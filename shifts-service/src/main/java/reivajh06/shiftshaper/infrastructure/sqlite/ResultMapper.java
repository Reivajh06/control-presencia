package reivajh06.shiftshaper.infrastructure.sqlite;

import java.sql.ResultSet;

public interface ResultMapper<R> {

	R map(ResultSet resultSet);
}
