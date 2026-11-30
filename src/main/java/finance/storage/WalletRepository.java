package finance.storage;

import finance.model.Wallet;

import java.nio.file.Path;
import java.util.Optional;

public interface WalletRepository {
    Optional<Wallet> load(String login);

    void save(Wallet wallet);

    Optional<Wallet> read(Path file);

    void write(Wallet wallet, Path file);
}
