package finance.model;

import java.math.BigDecimal;

public final class Transaction {
    private TransactionType type;
    private String category;
    private BigDecimal amount;

    public Transaction() {
    }

    public Transaction(TransactionType type, String category, BigDecimal amount) {
        this.type = type;
        this.category = category;
        this.amount = amount;
    }

    public TransactionType getType() {
        return type;
    }

    public String getCategory() {
        return category;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
