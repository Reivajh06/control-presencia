package reivajh06.shiftshaper.adapters;

import java.sql.ResultSet;

public interface ResultMapper<R> {

	R map(ResultSet resultSet);
}
