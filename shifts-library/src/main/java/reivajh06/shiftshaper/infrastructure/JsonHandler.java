package reivajh06.shiftshaper.infrastructure;

import com.google.gson.*;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class JsonHandler {

	private static final Gson GSON = new GsonBuilder()
			.registerTypeAdapter(LocalDateTime.class, (JsonSerializer<LocalDateTime>) (ts, t, j) -> new JsonPrimitive(ts.toString()))
			.registerTypeAdapter(LocalDateTime.class, (JsonDeserializer<LocalDateTime>) (json, t, j) -> LocalDateTime.parse(json.getAsString()))
			.registerTypeAdapter(LocalDate.class, (JsonSerializer<LocalDate>) (date, t, j) -> new JsonPrimitive(date.toString()))
			.registerTypeAdapter(LocalDate.class, (JsonDeserializer<LocalDate>) (json, t, j) -> LocalDate.parse(json.getAsString()))
			.registerTypeAdapter(LocalTime.class, (JsonSerializer<LocalTime>) (ts, t, j) -> new JsonPrimitive(ts.toString()))
			.registerTypeAdapter(LocalTime.class, (JsonDeserializer<LocalTime>)(json, t, j) -> LocalTime.parse(json.getAsString()))
			.registerTypeAdapter(Duration.class, (JsonSerializer<Duration>)(d, t, j) -> new JsonPrimitive(d.toString()))
			.registerTypeAdapter(Duration.class, (JsonDeserializer<Duration>)(json, t, j) -> Duration.parse(json.getAsString()))
			.create();

	public static String serialize(Object object) {
		return GSON.toJson(object);
	}

	public static <R> R deserialize(String json, Class<R> type) {
		return GSON.fromJson(json, type);
	}
}
