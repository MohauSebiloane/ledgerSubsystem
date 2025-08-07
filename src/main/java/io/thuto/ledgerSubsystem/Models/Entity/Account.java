package io.thuto.ledgerSubsystem.Models.Entity;

import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.index.Indexed;

import java.io.Serializable; // Important for Redis serialization
import java.math.BigDecimal;

@RedisHash("account") // Specifies the Redis Hash key prefix (e.g., "account:uuid")
public class Account implements Serializable { // Must be Serializable for Redis

    public enum AccountType {CURRENT, SAVING}
    public enum AccountStatus {ACTIVE, FROZEN, CLOSED}

    @Indexed
    @Id final private String accountId; // The external, business-friendly account identifier (e.g., "ACC-001")
    private BigDecimal balance;

    @Indexed
    private AccountType accountType; //

    @Indexed
    final private String ownerId; // ID of the user/student who owns this account
    final private String parentId;// ID of the associated Parent of the owner of the account

    @Indexed
    private AccountStatus status; // ACTIVE, CLOSED, FROZEN, etc.


    public Account(AccountType accountType, String accountId, String ownerId, String parentId) {
        // Call default constructor
        this.accountId = accountId;
        this.accountType = accountType;
        this.ownerId = ownerId;
        this.parentId = parentId;
        this.balance = BigDecimal.ZERO;

        //META DATA STUFF//
    }

    // --- Getters and Setters ---

    public String getAccountId() { return accountId; }

    public AccountType getAccountType() { return accountType; }
    public void setAccountType(AccountType accountType) { this.accountType = accountType; }

    public String getParentId() { return this.parentId; }

    public AccountStatus getStatus() { return status; }
    public void voidsetStatus(AccountStatus status) { this.status = status; }

    public BigDecimal getBalance() {return balance;}
    public void setBalance(BigDecimal balance) {this.balance = balance;}

    @Override
    public String toString() {
        return "Account{" +
                ", accountId='" + accountId + '\'' +
                ", accountType=" + accountType +
                ", ownerId='" + ownerId + '\'' +
                ", status=" + status +
                '}';
    }
}