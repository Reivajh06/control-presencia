package reivajh06.shiftshaper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.manager.AssistanceTolerance;
import reivajh06.shiftshaper.manager.ManagementApi;
import reivajh06.shiftshaper.manager.database.SqliteManagementDatabase;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ManagementApiPortTest {

	@TempDir Path dir;

	@Test
	void api_listens_on_the_given_port_with_the_given_database() throws Exception {
		Path databasePath = dir.resolve("custom/management.db");
		SqliteManagementDatabase database = SqliteManagementDatabase.connect(databasePath.toString());
		database.init();
		int port = freePort();
		ManagementApi api = new ManagementApi(port, database, new RecordingBroker(), new AssistanceTolerance());
		api.start();
		try {
			assertEquals(200, get(port, "/api/management/roles"));
			assertTrue(databasePath.toFile().isFile());
		} finally {
			api.stop();
			database.close();
		}
	}

	private static int freePort() throws IOException {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}

	private static int get(int port, String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
	}
}
