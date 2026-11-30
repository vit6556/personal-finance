package finance.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class Wallet {
    private String login;
    private List<Transaction> transactions = new ArrayList<>();
    private Map<String, BigDecimal> budgets = new LinkedHashMap<>();

    public Wallet() {
    }

    public Wallet(String login) {
        this.login = login;
    }

    public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }

    public Map<String, BigDecimal> getBudgets() {
        return Collections.unmodifiableMap(budgets);
    }

    public void add(Transaction transaction) {
        transactions.add(transaction);
    }

    public void setBudget(String category, BigDecimal limit) {
        budgets.put(category, limit);
    }

    public void replaceData(List<Transaction> newTransactions, Map<String, BigDecimal> newBudgets) {
        transactions = new ArrayList<>(newTransactions);
        budgets = new LinkedHashMap<>(newBudgets);
    }

    public BigDecimal total(TransactionType type) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Transaction transaction : transactions) {
            if (transaction.getType() == type) {
                sum = sum.add(transaction.getAmount());
            }
        }

        return sum;
    }

    public Map<String, BigDecimal> totalsByCategory(TransactionType type) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (Transaction transaction : transactions) {
            if (transaction.getType() != type) {
                continue;
            }

            totals.merge(transaction.getCategory(), transaction.getAmount(), BigDecimal::add);
        }

        return totals;
    }

    public BigDecimal balance() {
        return total(TransactionType.INCOME).subtract(total(TransactionType.EXPENSE));
    }

    public Optional<BigDecimal> budgetOf(String category) {
        if (!budgets.containsKey(category)) {
            return Optional.empty();
        }

        return Optional.of(budgets.get(category));
    }

    public BigDecimal spent(String category) {
        return totalsByCategory(TransactionType.EXPENSE).getOrDefault(category, BigDecimal.ZERO);
    }

    public boolean knowsCategory(TransactionType type, String category) {
        if (type == TransactionType.EXPENSE && budgets.containsKey(category)) {
            return true;
        }

        for (Transaction transaction : transactions) {
            if (transaction.getType() == type && category.equals(transaction.getCategory())) {
                return true;
            }
        }

        return false;
    }
}
