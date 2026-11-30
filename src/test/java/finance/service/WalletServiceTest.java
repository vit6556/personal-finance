package finance.service;

import finance.model.Transaction;
import finance.model.TransactionType;
import finance.model.Wallet;
import finance.support.MemoryWalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalletServiceTest {
    private WalletService wallets;

    @BeforeEach
    void setUp() {
        wallets = new WalletService(new MemoryWalletRepository());
        wallets.open("anna");
    }

    @Test
    void sample() {
        wallets.addIncome("Зарплата", new BigDecimal("20000"));
        wallets.addIncome("Зарплата", new BigDecimal("40000"));
        wallets.addIncome("Бонус", new BigDecimal("3000"));
        wallets.addExpense("Еда", new BigDecimal("300"));
        wallets.addExpense("Еда", new BigDecimal("500"));
        wallets.addExpense("Развлечения", new BigDecimal("3000"));
        wallets.addExpense("Коммунальные услуги", new BigDecimal("3000"));
        wallets.addExpense("Такси", new BigDecimal("1500"));
        wallets.setBudget("Еда", new BigDecimal("4000"));
        wallets.setBudget("Развлечения", new BigDecimal("3000"));
        wallets.setBudget("Коммунальные услуги", new BigDecimal("2500"));

        assertEquals("""
                Общий доход: 63,000.0
                Доходы по категориям:
                Зарплата: 60,000.0
                Бонус: 3,000.0
                Общие расходы: 8,300.0
                Расходы по категориям:
                Еда: 800.0
                Развлечения: 3,000.0
                Коммунальные услуги: 3,000.0
                Такси: 1,500.0
                Бюджет по категориям:
                Еда: 4,000.0, Оставшийся бюджет: 3,200.0
                Развлечения: 3,000.0, Оставшийся бюджет: 0.0
                Коммунальные услуги: 2,500.0, Оставшийся бюджет: -500.0
                Баланс: 54,700.0""", wallets.stats().getMessage());
    }

    @Test
    void sums() {
        wallets.addIncome("Зарплата", new BigDecimal("20000"));
        wallets.addIncome("Бонус", new BigDecimal("3000"));

        String report = wallets.sum(TransactionType.INCOME, List.of("Зарплата", "Бонус")).getMessage();

        assertTrue(report.contains("Зарплата: 20,000.0"));
        assertTrue(report.contains("Бонус: 3,000.0"));
        assertTrue(report.contains("Итого: 23,000.0"));
    }

    @Test
    void missingCategory() {
        wallets.addExpense("Еда", new BigDecimal("100"));

        ServiceResult result = wallets.sum(TransactionType.EXPENSE, List.of("Еда", "Кино"));

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("Кино"));
        assertFalse(result.getMessage().contains("Итого"));
    }

    @Test
    void replaceBudget() {
        wallets.addExpense("Еда", new BigDecimal("100"));
        wallets.setBudget("Еда", new BigDecimal("1000"));
        wallets.setBudget("Еда", new BigDecimal("400"));

        assertTrue(wallets.stats().getMessage().contains("Еда: 400.0, Оставшийся бюджет: 300.0"));
    }

    @Test
    void overBudget() {
        wallets.addIncome("Зарплата", new BigDecimal("10000"));
        wallets.setBudget("Еда", new BigDecimal("1000"));
        wallets.setBudget("Такси", new BigDecimal("500"));
        wallets.setBudget("Кино", new BigDecimal("100"));

        String almost = wallets.addExpense("Еда", new BigDecimal("800")).getMessage();
        String exact = wallets.addExpense("Такси", new BigDecimal("500")).getMessage();
        String over = wallets.addExpense("Кино", new BigDecimal("150")).getMessage();

        assertTrue(almost.contains("80%"));
        assertFalse(almost.contains("Превышен бюджет"));
        assertTrue(exact.contains("исчерпан"));
        assertFalse(exact.contains("Превышен бюджет"));
        assertTrue(over.contains("Превышен бюджет категории Кино"));
    }

    @Test
    void balance() {
        wallets.addIncome("Зарплата", new BigDecimal("100"));

        String zero = wallets.addExpense("Еда", new BigDecimal("100")).getMessage();
        String negative = wallets.addExpense("Еда", new BigDecimal("50")).getMessage();

        assertTrue(zero.contains("Баланс кошелька равен нулю"));
        assertFalse(zero.contains("Расходы превысили доходы"));
        assertTrue(negative.contains("Расходы превысили доходы"));
    }

    @Test
    void rejectAmount() {
        ServiceResult result = wallets.addIncome("Зарплата", BigDecimal.ZERO);

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("положительным"));
    }

    @Test
    void smallExpense() {
        wallets.setBudget("Еда", BigDecimal.ZERO);

        String message = wallets.addExpense("Еда", new BigDecimal("0.01")).getMessage();

        assertTrue(message.contains("Еда 0.01"));
        assertTrue(message.contains("потрачено 0.01, лимит 0.0"));
        assertTrue(message.contains("Превышен бюджет"));
    }

    @Test
    void fractions() {
        wallets.addIncome("Зарплата", new BigDecimal("300.55"));
        wallets.addIncome("Бонус", new BigDecimal("99.99"));
        wallets.addExpense("Еда", new BigDecimal("0.04"));

        String stats = wallets.stats().getMessage();

        assertTrue(stats.contains("300.55"));
        assertTrue(stats.contains("99.99"));
        assertTrue(stats.contains("0.04"));
    }

    @Test
    void negativeExpense() {
        MemoryWalletRepository repository = new MemoryWalletRepository();
        Wallet saved = new Wallet("anna");
        saved.add(new Transaction(TransactionType.EXPENSE, "Еда", new BigDecimal("-5")));
        repository.save(saved);

        WalletService loaded = new WalletService(repository);
        ServiceResult opened = loaded.open("anna");

        assertFalse(opened.isSuccess());
        assertTrue(opened.getMessage().contains("неположительной"));
        assertFalse(loaded.isOpen());
    }

    @Test
    void expenseWithoutBudget() {
        wallets.addExpense("Такси", new BigDecimal("1500"));

        String stats = wallets.stats().getMessage();

        assertTrue(stats.contains("Такси: 1,500.0"));
        assertTrue(stats.contains("Бюджет по категориям:\nнет"));
    }
}
