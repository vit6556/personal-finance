package finance.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

final class JsonCodec {
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private JsonCodec() {
    }
}
