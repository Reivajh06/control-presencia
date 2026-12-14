package reivajh06.shiftshaper.adapters.sqlite;

import java.sql.ResultSet;

public interface ResultMapper<R> {

	R map(ResultSet resultSet);
}
