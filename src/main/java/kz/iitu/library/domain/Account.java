package kz.iitu.library.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;

/**
 * Lab 9: a reader's deposit account, mapped to the table "accounts" that V1 and V2 create.
 * The schema comes from Flyway, not from this class: ddl-auto: validate only compares the two.
 * The rules of a debit and a credit live here, in the entity, so no service can skip them.
 */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_name", nullable = false, length = 120)
    private String ownerName;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountStatus status = AccountStatus.ACTIVE;

    // optimistic locking: every UPDATE is "... where id = ? and version = ?" and increments the version;
    // 0 rows updated means somebody committed first -> OptimisticLockException
    @Version
    private Long version;

    protected Account() { }

    public Account(String ownerName, BigDecimal balance) {
        this.ownerName = ownerName;
        this.balance = balance;
    }

    public void debit(BigDecimal amount) {
        requirePositive(amount);
        requireActive();
        if (balance.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient funds: " + ownerName + " has " + balance + ", needs " + amount);
        }
        balance = balance.subtract(amount);
    }

    public void credit(BigDecimal amount) {
        requirePositive(amount);
        requireActive();
        balance = balance.add(amount);
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
    }

    private void requireActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new IllegalStateException("Account of " + ownerName + " is " + status);
        }
    }

    public Long getId() { return id; }

    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }

    public BigDecimal getBalance() { return balance; }

    public AccountStatus getStatus() { return status; }
    public void setStatus(AccountStatus status) { this.status = status; }

    public Long getVersion() { return version; }

    @Override
    public String toString() {
        return "Account{id=" + id + ", owner='" + ownerName + "', balance=" + balance + ", version=" + version + "}";
    }
}
