package finance.storage;

import finance.model.Transaction;
import finance.model.TransactionType;
import finance.model.Wallet;
import finance.service.ServiceResult;
import finance.service.WalletService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonWalletRepositoryTest {
    @TempDir
    Path dir;

    @Test
    void roundTripsCyrillicWallet() {
        JsonWalletRepository repository = new JsonWalletRepository(dir);
        Wallet wallet = new Wallet("анна");
        wallet.add(new Transaction(TransactionType.EXPENSE, "Еда", new BigDecimal("300.5")));
        wallet.setBudget("Еда", new BigDecimal("4000"));

        repository.save(wallet);
        Wallet loaded = repository.load("анна").orElseThrow();

        assertEquals("Еда", loaded.getTransactions().get(0).getCategory());
        assertEquals(0, new BigDecimal("300.5").compareTo(loaded.getTransactions().get(0).getAmount()));
        assertEquals(0, new BigDecimal("4000").compareTo(loaded.budgetOf("Еда").orElseThrow()));
    }

    @Test
    void missingFileIsEmpty() {
        JsonWalletRepository repository = new JsonWalletRepository(dir);

        assertTrue(repository.load("nobody").isEmpty());
    }

    @Test
    void brokenJsonFails() throws Exception {
        Path file = dir.resolve("broken.json");
        Files.writeString(file, "{");
        JsonWalletRepository repository = new JsonWalletRepository(dir);

        assertThrows(StorageException.class, () -> repository.read(file));
    }

    @Test
    void importRejectsBrokenSnapshotAndKeepsMemory(@TempDir Path dir) throws Exception {
        JsonWalletRepository repository = new JsonWalletRepository(dir.resolve("wallets"));
        WalletService wallets = new WalletService(repository);
        wallets.open("anna");
        wallets.addIncome("Зарплата", new BigDecimal("100"));

        Path snapshot = dir.resolve("bad.json");
        Files.writeString(snapshot, """
                {"login":"anna","transactions":[{"type":"EXPENSE","category":"Еда","amount":-5}],"budgets":{}}
                """);

        ServiceResult imported = wallets.importFrom(snapshot);

        assertFalse(imported.isSuccess());
        assertTrue(wallets.stats().getMessage().contains("Общий доход: 100.0"));
        assertTrue(wallets.stats().getMessage().contains("Общие расходы: 0.0"));
    }
}
