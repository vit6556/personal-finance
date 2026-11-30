package finance.cli;

import finance.service.AuthService;
import finance.service.WalletService;
import finance.storage.JsonUserRepository;
import finance.storage.JsonWalletRepository;
import finance.support.MemoryUserRepository;
import finance.support.MemoryWalletRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandLoopTest {
    @Test
    void rejectsFinanceCommandBeforeLogin() {
        CommandLoop loop = loop(new MemoryUserRepository(), new MemoryWalletRepository());

        String message = loop.execute("expense Еда 300").text();

        assertTrue(message.contains("вход"));
    }

    @Test
    void helpListsExamples() {
        CommandLoop loop = loop(new MemoryUserRepository(), new MemoryWalletRepository());

        String help = loop.execute("help").text();

        assertTrue(help.contains("register anna secret"));
        assertTrue(help.contains("expense \"Коммунальные услуги\" 3000"));
        assertTrue(help.contains("sum expense Еда Такси"));
        assertTrue(help.contains("export backup.json"));
    }

    @Test
    void reportsUnknownCommand() {
        CommandLoop loop = loop(new MemoryUserRepository(), new MemoryWalletRepository());

        String message = loop.execute("nope").text();

        assertTrue(message.contains("Неизвестная команда"));
        assertFalse(loop.execute("nope").exit());
    }

    @Test
    void keepsRunningAfterBadPath() {
        CommandLoop loop = loggedIn();

        CommandResult failed = loop.execute("export bad\u0000name");

        assertFalse(failed.exit());
        assertTrue(failed.text().contains("Не удалось выполнить команду"));
        assertTrue(loop.execute("help").text().contains("register anna secret"));
    }

    @Test
    void reportsUnclosedQuote() {
        CommandLoop loop = loop(new MemoryUserRepository(), new MemoryWalletRepository());

        String message = loop.execute("expense \"Еда 300").text();

        assertTrue(message.contains("Незакрытая кавычка"));
    }

    @Test
    void acceptsQuotedCategoryAndRejectsBadAmount() {
        CommandLoop loop = loggedIn();

        String added = loop.execute("expense \"Коммунальные услуги\" 3000").text();
        String rejected = loop.execute("expense Еда -5").text();

        assertTrue(added.contains("Коммунальные услуги"));
        assertTrue(rejected.contains("положительным"));
    }

    @Test
    void writesStatsToFile(@TempDir Path dir) throws Exception {
        CommandLoop loop = loggedIn();
        loop.execute("income Зарплата 20000");
        Path report = dir.resolve("report.txt");

        String message = loop.execute("stats " + report).text();

        assertTrue(message.contains("Сводка записана"));
        assertTrue(Files.exists(report));
        assertTrue(Files.readString(report).contains("Общий доход: 20,000.0"));
    }

    @Test
    void exportsAndImportsSnapshot() {
        MemoryWalletRepository repository = new MemoryWalletRepository();
        CommandLoop loop = loop(new MemoryUserRepository(), repository);
        loop.execute("register anna secret");
        loop.execute("login anna secret");
        loop.execute("income Зарплата 100");
        loop.execute("export backup.json");
        loop.execute("expense Еда 40");

        String imported = loop.execute("import backup.json").text();
        String stats = loop.execute("stats").text();

        assertTrue(imported.contains("загружен"));
        assertTrue(stats.contains("Общий доход: 100.0"));
        assertTrue(stats.contains("Общие расходы: 0.0"));
    }

    @Test
    void keepsSeparateWalletsForTwoUsers() {
        CommandLoop loop = loggedIn();
        loop.execute("income Зарплата 10");
        loop.execute("logout");
        loop.execute("register boris secret");
        loop.execute("login boris secret");
        loop.execute("income Зарплата 5");
        loop.execute("logout");
        loop.execute("login anna secret");

        String anna = loop.execute("stats").text();
        loop.execute("logout");
        loop.execute("login boris secret");
        String boris = loop.execute("stats").text();

        assertTrue(anna.contains("Общий доход: 10.0"));
        assertTrue(boris.contains("Общий доход: 5.0"));
    }

    @Test
    void savesOnExitAndLoadsOnLogin(@TempDir Path dir) {
        JsonUserRepository users = new JsonUserRepository(dir.resolve("users.json"));
        JsonWalletRepository wallets = new JsonWalletRepository(dir.resolve("wallets"));
        AuthService auth = new AuthService(users);
        CommandLoop first = new CommandLoop(auth, new WalletService(wallets));
        first.execute("register anna secret");
        first.execute("login anna secret");
        first.execute("income Зарплата 20000");

        CommandResult exit = first.execute("exit");

        CommandLoop second = new CommandLoop(new AuthService(users), new WalletService(wallets));
        second.execute("login anna secret");
        String stats = second.execute("stats").text();

        assertTrue(exit.exit());
        assertTrue(exit.text().contains("Кошелёк сохранён"));
        assertTrue(stats.contains("Общий доход: 20,000.0"));
        assertTrue(Files.exists(dir.resolve("wallets").resolve("anna.json")));
    }

    private CommandLoop loggedIn() {
        CommandLoop loop = loop(new MemoryUserRepository(), new MemoryWalletRepository());
        loop.execute("register anna secret");
        loop.execute("login anna secret");

        return loop;
    }

    private CommandLoop loop(MemoryUserRepository users, MemoryWalletRepository wallets) {
        return new CommandLoop(new AuthService(users), new WalletService(wallets));
    }
}
