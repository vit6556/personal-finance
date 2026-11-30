package finance.support;

import finance.model.Transaction;
import finance.model.Wallet;
import finance.storage.WalletRepository;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class MemoryWalletRepository implements WalletRepository {
    private final Map<String, Wallet> byLogin = new HashMap<>();
    private final Map<Path, Wallet> byPath = new HashMap<>();

    @Override
    public Optional<Wallet> load(String login) {
        return Optional.ofNullable(byLogin.get(login)).map(this::copy);
    }

    @Override
    public void save(Wallet wallet) {
        byLogin.put(wallet.getLogin(), copy(wallet));
    }

    @Override
    public Optional<Wallet> read(Path file) {
        return Optional.ofNullable(byPath.get(file)).map(this::copy);
    }

    @Override
    public void write(Wallet wallet, Path file) {
        byPath.put(file, copy(wallet));
    }

    private Wallet copy(Wallet wallet) {
        Wallet copy = new Wallet(wallet.getLogin());
        for (Transaction transaction : wallet.getTransactions()) {
            copy.add(new Transaction(transaction.getType(), transaction.getCategory(), transaction.getAmount()));
        }

        wallet.getBudgets().forEach(copy::setBudget);

        return copy;
    }
}
