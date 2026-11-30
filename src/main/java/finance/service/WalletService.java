package finance.service;

import finance.model.Transaction;
import finance.model.TransactionType;
import finance.model.Wallet;
import finance.storage.StorageException;
import finance.storage.WalletRepository;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class WalletService {
    private static final BigDecimal EIGHTY_PERCENT = new BigDecimal("0.8");
    private final WalletRepository repository;
    private Wallet wallet;

    public WalletService(WalletRepository repository) {
        this.repository = repository;
    }

    public boolean isOpen() {
        return wallet != null;
    }

    public ServiceResult open(String login) {
        try {
            Wallet loaded = repository.load(login).orElseGet(() -> new Wallet(login));
            loaded.setLogin(login);

            String error = validateSnapshot(loaded);
            if (error != null) {
                wallet = null;

                return ServiceResult.fail(error);
            }

            wallet = loaded;

            return ServiceResult.ok("Кошелёк открыт.");
        } catch (StorageException exception) {
            wallet = null;

            return ServiceResult.fail("Не удалось загрузить кошелёк: " + exception.getMessage());
        }
    }

    public void close() {
        wallet = null;
    }

    public ServiceResult save() {
        if (wallet == null) {
            return ServiceResult.ok("");
        }

        try {
            repository.save(wallet);

            return ServiceResult.ok("Кошелёк сохранён.");
        } catch (StorageException exception) {
            return ServiceResult.fail("Не удалось сохранить кошелёк: " + exception.getMessage());
        }
    }

    public ServiceResult addIncome(String category, BigDecimal amount) {
        String error = checkSession(category, amount, "income Зарплата 20000");
        if (error != null) {
            return ServiceResult.fail(error);
        }

        String name = category.trim();
        wallet.add(new Transaction(TransactionType.INCOME, name, amount));

        return ServiceResult.ok("Доход добавлен: " + name + " " + money(amount));
    }

    public ServiceResult addExpense(String category, BigDecimal amount) {
        String error = checkSession(category, amount, "expense Еда 300");
        if (error != null) {
            return ServiceResult.fail(error);
        }

        String name = category.trim();
        wallet.add(new Transaction(TransactionType.EXPENSE, name, amount));
        List<String> alerts = budgetAlerts(name);
        addBalanceAlerts(alerts);

        return withAlerts("Расход добавлен: " + name + " " + money(amount), alerts);
    }

    public ServiceResult setBudget(String category, BigDecimal limit) {
        if (wallet == null) {
            return ServiceResult.fail(loginRequired());
        }

        if (category == null || category.isBlank()) {
            return ServiceResult.fail("Категория не может быть пустой. Пример: budget Еда 4000");
        }

        if (limit == null || limit.compareTo(BigDecimal.ZERO) < 0) {
            return ServiceResult.fail("Лимит должен быть неотрицательным числом. Пример: budget Еда 4000");
        }

        String name = category.trim();
        wallet.setBudget(name, limit);
        List<String> alerts = budgetAlerts(name);
        addBalanceAlerts(alerts);

        return withAlerts("Бюджет установлен: " + name + " " + money(limit), alerts);
    }

    public ServiceResult stats() {
        if (wallet == null) {
            return ServiceResult.fail(loginRequired());
        }

        return ServiceResult.ok(renderStats());
    }

    public ServiceResult sum(TransactionType type, List<String> categories) {
        if (wallet == null) {
            return ServiceResult.fail(loginRequired());
        }

        if (categories == null || categories.isEmpty()) {
            return ServiceResult.fail("Укажите хотя бы одну категорию. Пример: sum expense Еда Такси");
        }

        Set<String> unique = new LinkedHashSet<>();
        for (String category : categories) {
            if (category == null || category.isBlank()) {
                return ServiceResult.fail("Категория не может быть пустой. Пример: sum expense Еда Такси");
            }

            unique.add(category.trim());
        }

        List<String> missing = new ArrayList<>();
        for (String category : unique) {
            if (!wallet.knowsCategory(type, category)) {
                missing.add(category);
            }
        }

        if (!missing.isEmpty()) {
            return ServiceResult.fail("Категория не найдена: " + String.join(", ", missing));
        }

        Map<String, BigDecimal> totals = wallet.totalsByCategory(type);
        StringBuilder report = new StringBuilder();

        BigDecimal total = BigDecimal.ZERO;
        for (String category : unique) {
            BigDecimal value = totals.getOrDefault(category, BigDecimal.ZERO);
            total = total.add(value);
            report.append(category).append(": ").append(money(value)).append('\n');
        }

        report.append("Итого: ").append(money(total));

        return ServiceResult.ok(report.toString());
    }

    public ServiceResult history() {
        if (wallet == null) {
            return ServiceResult.fail(loginRequired());
        }

        if (wallet.getTransactions().isEmpty()) {
            return ServiceResult.ok("Операций пока нет.");
        }

        StringBuilder report = new StringBuilder();
        for (Transaction transaction : wallet.getTransactions()) {
            String kind = transaction.getType() == TransactionType.INCOME ? "Доход" : "Расход";
            report.append(kind)
                    .append(" | ")
                    .append(transaction.getCategory())
                    .append(" | ")
                    .append(money(transaction.getAmount()))
                    .append('\n');
        }

        return ServiceResult.ok(report.toString().stripTrailing());
    }

    public ServiceResult exportTo(Path file) {
        if (wallet == null) {
            return ServiceResult.fail(loginRequired());
        }

        try {
            repository.write(wallet, file);

            return ServiceResult.ok("Кошелёк выгружен в " + file);
        } catch (StorageException exception) {
            return ServiceResult.fail("Не удалось записать файл: " + exception.getMessage());
        }
    }

    public ServiceResult importFrom(Path file) {
        if (wallet == null) {
            return ServiceResult.fail(loginRequired());
        }

        try {
            Optional<Wallet> loaded = repository.read(file);
            if (loaded.isEmpty()) {
                return ServiceResult.fail("Файл не найден: " + file);
            }

            Wallet snapshot = loaded.get();

            String error = validateSnapshot(snapshot);
            if (error != null) {
                return ServiceResult.fail(error);
            }

            wallet.replaceData(snapshot.getTransactions(), snapshot.getBudgets());

            return ServiceResult.ok("Кошелёк загружен из " + file);
        } catch (StorageException exception) {
            return ServiceResult.fail("Не удалось прочитать файл: " + exception.getMessage());
        }
    }

    private String renderStats() {
        StringBuilder report = new StringBuilder();
        report.append("Общий доход: ")
                .append(money(wallet.total(TransactionType.INCOME)))
                .append('\n');
        report.append("Доходы по категориям:\n");
        appendCategories(report, wallet.totalsByCategory(TransactionType.INCOME));

        report.append("Общие расходы: ")
                .append(money(wallet.total(TransactionType.EXPENSE)))
                .append('\n');
        report.append("Расходы по категориям:\n");
        appendCategories(report, wallet.totalsByCategory(TransactionType.EXPENSE));

        report.append("Бюджет по категориям:\n");

        if (wallet.getBudgets().isEmpty()) {
            report.append("нет\n");
        } else {
            for (Map.Entry<String, BigDecimal> entry : wallet.getBudgets().entrySet()) {
                BigDecimal left = entry.getValue().subtract(wallet.spent(entry.getKey()));
                report.append(entry.getKey())
                        .append(": ")
                        .append(money(entry.getValue()))
                        .append(", Оставшийся бюджет: ")
                        .append(money(left))
                        .append('\n');
            }
        }

        report.append("Баланс: ").append(money(wallet.balance()));

        return report.toString();
    }

    private void appendCategories(StringBuilder report, Map<String, BigDecimal> totals) {
        if (totals.isEmpty()) {
            report.append("нет\n");

            return;
        }

        for (Map.Entry<String, BigDecimal> entry : totals.entrySet()) {
            report.append(entry.getKey())
                    .append(": ")
                    .append(money(entry.getValue()))
                    .append('\n');
        }
    }

    private List<String> budgetAlerts(String category) {
        List<String> alerts = new ArrayList<>();

        Optional<BigDecimal> limit = wallet.budgetOf(category);
        if (limit.isEmpty()) {
            return alerts;
        }

        BigDecimal spent = wallet.spent(category);
        BigDecimal max = limit.get();

        int comparison = spent.compareTo(max);
        if (comparison > 0) {
            alerts.add("Превышен бюджет категории " + category
                    + ": потрачено " + money(spent)
                    + ", лимит " + money(max));
        } else if (comparison == 0 && max.compareTo(BigDecimal.ZERO) > 0) {
            alerts.add("Лимит категории " + category + " исчерпан: потрачено "
                    + money(spent) + " из " + money(max));
        } else if (max.compareTo(BigDecimal.ZERO) > 0
                && spent.compareTo(max.multiply(EIGHTY_PERCENT)) >= 0) {
            alerts.add("Использовано не меньше 80% бюджета категории " + category
                    + ": потрачено " + money(spent)
                    + " из " + money(max));
        }

        return alerts;
    }

    private void addBalanceAlerts(List<String> alerts) {
        if (wallet.getTransactions().isEmpty()) {
            return;
        }

        int comparison = wallet.balance().compareTo(BigDecimal.ZERO);
        if (comparison < 0) {
            alerts.add("Расходы превысили доходы.");
        } else if (comparison == 0) {
            alerts.add("Баланс кошелька равен нулю.");
        }
    }

    private String validateSnapshot(Wallet snapshot) {
        int index = 1;
        for (Transaction transaction : snapshot.getTransactions()) {
            if (transaction.getType() == null) {
                return "В файле операция " + index + " без типа.";
            }

            if (transaction.getCategory() == null || transaction.getCategory().isBlank()) {
                return "В файле операция " + index + " без категории.";
            }

            if (transaction.getAmount() == null || transaction.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                return "В файле операция " + index + " с неположительной суммой.";
            }

            index++;
        }

        for (Map.Entry<String, BigDecimal> entry : snapshot.getBudgets().entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) {
                return "В файле бюджет без категории.";
            }

            if (entry.getValue() == null || entry.getValue().compareTo(BigDecimal.ZERO) < 0) {
                return "В файле отрицательный бюджет категории " + entry.getKey() + ".";
            }
        }

        return null;
    }

    private String checkSession(String category, BigDecimal amount, String example) {
        if (wallet == null) {
            return loginRequired();
        }

        if (category == null || category.isBlank()) {
            return "Категория не может быть пустой. Пример: " + example;
        }

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return "Сумма должна быть положительным числом. Пример: " + example;
        }

        return null;
    }

    private ServiceResult withAlerts(String header, List<String> alerts) {
        if (alerts.isEmpty()) {
            return ServiceResult.ok(header);
        }

        return ServiceResult.ok(header + "\n" + String.join("\n", alerts));
    }

    private String loginRequired() {
        return "Сначала выполните вход. Пример: login anna secret";
    }

    private static String money(BigDecimal value) {
        DecimalFormat format = new DecimalFormat(
                "#,##0.0", DecimalFormatSymbols.getInstance(Locale.US));
        format.setMaximumFractionDigits(Math.max(value.stripTrailingZeros().scale(), 1));

        return format.format(value);
    }
}
