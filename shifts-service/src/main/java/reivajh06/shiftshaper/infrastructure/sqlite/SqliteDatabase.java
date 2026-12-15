package reivajh06.shiftshaper.infrastructure.sqlite;


import reivajh06.shiftshaper.infrastructure.exceptions.DatabaseException;

import java.io.File;
import java.io.IOException;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public abstract class SqliteDatabase implements AutoCloseable {

	private static final String JDBC_TAG = "jdbc:sqlite:";

	private final Connection connection;

	protected SqliteDatabase(String databasePath) {
		File file = new File(databasePath);
		file.getAbsoluteFile().getParentFile().mkdirs();

		try {
			file.createNewFile();
			connection = DriverManager.getConnection(JDBC_TAG + databasePath);

		} catch (IOException e) {
			throw new DatabaseException("Error while creating database file of path %s".formatted(databasePath), e);

		} catch (SQLException e) {
			throw new DatabaseException("Connection with database of path %s has failed".formatted(databasePath), e);
		}
	}

	protected <R> List<R> execute(String sentence, List<Object> params, ResultMapper<R> mapper) {
		try(Statement statement = createStatement(sentence, params)) {

			if(statement instanceof PreparedStatement) ((PreparedStatement) statement).execute();
			else statement.execute(sentence);

			return mapper == null ?
					List.of()
					: getStatementResult(mapper, statement);

		} catch (SQLException e) {
			throw new DatabaseException("Error while executing sql sentence %s. The sentence may be malformed or have corrupted values".formatted(sentence), e);
		}
	}

	protected void execute(String sentence) {
		execute(sentence, List.of(), null);
	}

	protected void execute(String sentence, List<Object> params) {
		execute(sentence, params, null);
	}

	protected boolean exists(String sentence, List<Object> params) {
		return execute(sentence, params, r -> {
			try {
				return r.getBoolean(1);
			} catch (SQLException e) {
				throw new DatabaseException("Error while checking existence with sentence %s".formatted(sentence), e);
			}
		}).getFirst();
	}

	private <R> List<R> getStatementResult(ResultMapper<R> mapper, Statement statement) throws SQLException {
		try(ResultSet resultsPointer = statement.getResultSet()) {
			List<R> resultsList = new ArrayList<>();

			while(resultsPointer != null && resultsPointer.next()) {
				resultsList.add(mapper.map(resultsPointer));
			}
			return resultsList;
		}
	}

	private Statement createStatement(String sentence, List<Object> params) throws SQLException {
		if(params.isEmpty()) return connection.createStatement();

		PreparedStatement statement = connection.prepareStatement(sentence);
		for(int i = 0; i < params.size(); i++) {
			statement.setObject(i + 1, params.get(i));
		}

		return statement;
	}

	@Override
	public void close() throws Exception {
		connection.close();
	}
}
