package reivajh06.shiftshaper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.shiftshaper.datahub.DatahubApi;
import reivajh06.shiftshaper.infrastructure.datalake.JsonDatalake;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DatahubApiPortTest {

	@TempDir Path dir;

	@Test
	void api_listens_on_the_given_port() throws Exception {
		int port = freePort();
		DatahubApi api = new DatahubApi(port, new JsonDatalake(dir.resolve("datalake").toString()));
		api.start();
		try {
			assertEquals(200, get(port, "/api/datahub/history/" + UUID.randomUUID() + "?from=2026-12-14&to=2026-12-20"));
		} finally {
			api.stop();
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
