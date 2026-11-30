package finance.storage;

import com.google.gson.JsonSyntaxException;
import finance.model.Wallet;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public final class JsonWalletRepository implements WalletRepository {
    private final Path directory;

    public JsonWalletRepository(Path directory) {
        this.directory = directory;
    }

    @Override
    public Optional<Wallet> load(String login) {
        return read(fileFor(login));
    }

    @Override
    public void save(Wallet wallet) {
        write(wallet, fileFor(wallet.getLogin()));
    }

    private Path fileFor(String login) {
        String encoded = URLEncoder.encode(login, StandardCharsets.UTF_8);

        return directory.resolve(encoded + ".json");
    }

    @Override
    public Optional<Wallet> read(Path file) {
        if (Files.notExists(file)) {
            return Optional.empty();
        }

        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            if (json.isBlank()) {
                return Optional.empty();
            }

            Wallet wallet = JsonCodec.GSON.fromJson(json, Wallet.class);
            if (wallet == null) {
                return Optional.empty();
            }

            return Optional.of(wallet);
        } catch (IOException exception) {
            throw new StorageException("не удалось прочитать " + file, exception);
        } catch (JsonSyntaxException exception) {
            throw new StorageException("повреждён файл " + file, exception);
        }
    }

    @Override
    public void write(Wallet wallet, Path file) {
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            Files.writeString(file, JsonCodec.GSON.toJson(wallet), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new StorageException("не удалось записать " + file, exception);
        }
    }
}
