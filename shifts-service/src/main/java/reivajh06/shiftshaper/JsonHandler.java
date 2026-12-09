package reivajh06.shiftshaper;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public class JsonHandler {

	private static final Gson GSON = new GsonBuilder().create();

	public static String serialize(Object object) {
		return GSON.toJson(object);
	}

	public static <R> R deserialize(String json, Class<R> type) {
		return GSON.fromJson(json, type);
	}
}
