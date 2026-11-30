package finance;

import finance.cli.CommandLoop;
import finance.cli.CommandResult;
import finance.service.AuthService;
import finance.service.WalletService;
import finance.storage.JsonUserRepository;
import finance.storage.JsonWalletRepository;
import finance.storage.StorageException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Scanner;

public final class Main {
    public static void main(String[] args) {
        Path dataDir = Path.of("data");
        try {
            AuthService auth = new AuthService(new JsonUserRepository(dataDir.resolve("users.json")));
            WalletService wallets = new WalletService(new JsonWalletRepository(dataDir.resolve("wallets")));
            run(new CommandLoop(auth, wallets));
        } catch (StorageException exception) {
            System.err.println("Не удалось открыть данные: " + exception.getMessage());
        }
    }

    private static void run(CommandLoop loop) {
        System.out.println("Личные финансы. Введите help, чтобы увидеть команды.");
        Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);

        while (true) {
            System.out.print("> ");

            if (!scanner.hasNextLine()) {
                System.out.println();

                return;
            }

            CommandResult result = loop.execute(scanner.nextLine());
            if (!result.text().isEmpty()) {
                System.out.println(result.text());
            }

            if (result.exit()) {
                return;
            }
        }
    }

    private Main() {
    }
}
