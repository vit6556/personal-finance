package finance.cli;

import finance.model.TransactionType;
import finance.service.AuthService;
import finance.service.ServiceResult;
import finance.service.WalletService;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class CommandLoop {
    static final String HELP = """
            Команды:
              help
                  пример: help
              register <логин> <пароль>
                  пример: register anna secret
              login <логин> <пароль>
                  пример: login anna secret
              income <категория> <сумма>
                  пример: income Зарплата 20000
              expense <категория> <сумма>
                  пример: expense "Коммунальные услуги" 3000
              budget <категория> <лимит>
                  пример: budget Еда 4000
              stats [файл]
                  пример: stats
                  пример: stats report.txt
              sum income|expense <категория> [категория...]
                  пример: sum expense Еда Такси
              history
                  пример: history
              export <файл>
                  пример: export backup.json
              import <файл>
                  пример: import backup.json
              logout
                  пример: logout
              exit
                  пример: exit

            Категория из нескольких слов берётся в кавычки.
            Сумма - положительное число, дробная часть через точку: 300 или 300.50
            """;

    private final AuthService authService;
    private final WalletService walletService;
    private final CommandParser parser = new CommandParser();

    public CommandLoop(AuthService authService, WalletService walletService) {
        this.authService = authService;
        this.walletService = walletService;
    }

    public CommandResult execute(String line) {
        if (line == null || line.isBlank()) {
            return CommandResult.message("Пустая команда. Введите help.");
        }

        ParseResult parsed = parser.parse(line.strip());
        if (parsed.isError()) {
            return CommandResult.message(parsed.error());
        }

        try {
            List<String> tokens = parsed.tokens();
            String command = tokens.get(0);

            return switch (command) {
                case "help" -> help(tokens);
                case "register" -> register(tokens);
                case "login" -> login(tokens);
                case "logout" -> logout(tokens);
                case "exit" -> exit(tokens);
                case "income" -> moneyCommand(tokens, "income Зарплата 20000", true);
                case "expense" -> moneyCommand(tokens, "expense Еда 300", false);
                case "budget" -> budget(tokens);
                case "stats" -> stats(tokens);
                case "sum" -> sum(tokens);
                case "history" -> history(tokens);
                case "export" -> pathCommand(tokens, "export backup.json", true);
                case "import" -> pathCommand(tokens, "import backup.json", false);
                default -> CommandResult.message("Неизвестная команда: " + command + ". Введите help.");
            };
        } catch (RuntimeException exception) {
            return CommandResult.message("Не удалось выполнить команду. Проверьте ввод.");
        }
    }

    private CommandResult help(List<String> tokens) {
        if (tokens.size() != 1) {
            return usage("help");
        }

        return CommandResult.message(HELP.strip());
    }

    private CommandResult register(List<String> tokens) {
        if (tokens.size() != 3) {
            return usage("register anna secret");
        }

        return from(authService.register(tokens.get(1), tokens.get(2)));
    }

    private CommandResult login(List<String> tokens) {
        if (tokens.size() != 3) {
            return usage("login anna secret");
        }

        if (walletService.isOpen()) {
            return CommandResult.message("Сначала выполните logout. Пример: logout");
        }

        ServiceResult auth = authService.login(tokens.get(1), tokens.get(2));
        if (!auth.isSuccess()) {
            return from(auth);
        }

        ServiceResult opened = walletService.open(tokens.get(1));
        if (!opened.isSuccess()) {
            return from(opened);
        }

        return CommandResult.message(auth.getMessage());
    }

    private CommandResult logout(List<String> tokens) {
        if (tokens.size() != 1) {
            return usage("logout");
        }

        if (!walletService.isOpen()) {
            return CommandResult.message("Вы не вошли в систему. Пример: login anna secret");
        }

        ServiceResult saved = walletService.save();
        if (!saved.isSuccess()) {
            return from(saved);
        }

        walletService.close();

        return CommandResult.message("Вы вышли из системы. Кошелёк сохранён.");
    }

    private CommandResult exit(List<String> tokens) {
        if (tokens.size() != 1) {
            return usage("exit");
        }

        boolean open = walletService.isOpen();
        if (open) {
            ServiceResult saved = walletService.save();
            if (!saved.isSuccess()) {
                return from(saved);
            }

            walletService.close();
        }

        ServiceResult stored = authService.save();
        if (!stored.isSuccess()) {
            return from(stored);
        }

        String text = open ? "Кошелёк сохранён. До свидания." : "До свидания.";

        return CommandResult.exit(text);
    }

    private CommandResult moneyCommand(List<String> tokens, String example, boolean income) {
        if (tokens.size() != 3) {
            return CommandResult.message(
                    "Неверное число аргументов. Категория из нескольких слов берётся в кавычки. Пример: " + example);
        }

        BigDecimal amount = parseAmount(tokens.get(2), false);
        if (amount == null) {
            return CommandResult.message("Сумма должна быть положительным числом, например 300 или 300.50");
        }

        ServiceResult result = income
                ? walletService.addIncome(tokens.get(1), amount)
                : walletService.addExpense(tokens.get(1), amount);

        return from(result);
    }

    private CommandResult budget(List<String> tokens) {
        if (tokens.size() != 3) {
            return CommandResult.message(
                    "Неверное число аргументов. Категория из нескольких слов берётся в кавычки. "
                            + "Пример: budget Еда 4000");
        }

        BigDecimal limit = parseAmount(tokens.get(2), true);
        if (limit == null) {
            return CommandResult.message("Лимит должен быть неотрицательным числом. Пример: budget Еда 4000");
        }

        return from(walletService.setBudget(tokens.get(1), limit));
    }

    private CommandResult stats(List<String> tokens) {
        if (tokens.size() == 1) {
            return from(walletService.stats());
        }

        if (tokens.size() != 2) {
            return usage("stats report.txt");
        }

        ServiceResult stats = walletService.stats();
        if (!stats.isSuccess()) {
            return from(stats);
        }

        try {
            Path file = Path.of(tokens.get(1));

            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            Files.writeString(file, stats.getMessage() + System.lineSeparator(), StandardCharsets.UTF_8);

            return CommandResult.message("Сводка записана в " + file);
        } catch (IOException exception) {
            return CommandResult.message("Не удалось записать файл: " + exception.getMessage());
        }
    }

    private CommandResult sum(List<String> tokens) {
        if (tokens.size() < 3) {
            return usage("sum expense Еда Такси");
        }

        TransactionType type = parseType(tokens.get(1));
        if (type == null) {
            return CommandResult.message("Укажите income или expense. Пример: sum expense Еда Такси");
        }

        return from(walletService.sum(type, tokens.subList(2, tokens.size())));
    }

    private CommandResult history(List<String> tokens) {
        if (tokens.size() != 1) {
            return usage("history");
        }

        return from(walletService.history());
    }

    private CommandResult pathCommand(List<String> tokens, String example, boolean export) {
        if (tokens.size() != 2) {
            return usage(example);
        }

        Path path = Path.of(tokens.get(1));
        ServiceResult result = export ? walletService.exportTo(path) : walletService.importFrom(path);

        return from(result);
    }

    private BigDecimal parseAmount(String token, boolean allowZero) {
        if (!token.matches("\\d+(\\.\\d+)?")) {
            return null;
        }

        BigDecimal value = new BigDecimal(token);
        if (!allowZero && value.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }

        return value;
    }

    private TransactionType parseType(String token) {
        return switch (token) {
            case "income" -> TransactionType.INCOME;
            case "expense" -> TransactionType.EXPENSE;
            default -> null;
        };
    }

    private CommandResult from(ServiceResult result) {
        return CommandResult.message(result.getMessage());
    }

    private CommandResult usage(String example) {
        return CommandResult.message("Неверное число аргументов. Пример: " + example);
    }
}
