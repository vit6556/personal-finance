package finance.storage;

import com.google.gson.JsonSyntaxException;
import finance.model.User;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class JsonUserRepository implements UserRepository {
    private final Path file;

    public JsonUserRepository(Path file) {
        this.file = file;
    }

    @Override
    public Optional<User> findByLogin(String login) {
        for (User user : findAll()) {
            if (login.equals(user.getLogin())) {
                return Optional.of(user);
            }
        }

        return Optional.empty();
    }

    @Override
    public List<User> findAll() {
        if (Files.notExists(file)) {
            return List.of();
        }

        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            if (json.isBlank()) {
                return List.of();
            }

            User[] users = JsonCodec.GSON.fromJson(json, User[].class);
            if (users == null) {
                return List.of();
            }

            return new ArrayList<>(Arrays.asList(users));
        } catch (IOException exception) {
            throw new StorageException("не удалось прочитать " + file, exception);
        } catch (JsonSyntaxException exception) {
            throw new StorageException("повреждён файл " + file, exception);
        }
    }

    @Override
    public void save(List<User> users) {
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            Files.writeString(file, JsonCodec.GSON.toJson(users), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new StorageException("не удалось записать " + file, exception);
        }
    }
}
