package io.thuto.ledgerSubsystem.Models.Entity;

import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.index.Indexed;

import java.io.Serializable; // Important for Redis serialization
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@RedisHash("account") // Specifies the Redis Hash key prefix (e.g., "account:uuid")
public class Account implements Serializable { // Must be Serializable for Redis

    public enum AccountType {PARENT, STUDENT, SAVING}
    public enum AccountStatus {ACTIVE, FROZEN, CLOSED}

    @Indexed
    @Id private String accountId; // The external, business-friendly account identifier (e.g., "ACC-001")
    private BigDecimal balance;

    @Indexed
    private AccountType accountType; // Enum: CURRENT, SAVINGS, LOAN, etc.

    @Indexed
    private String ownerId; // ID of the user/customer who owns this account


    @Indexed
    private AccountStatus status; // ACTIVE, CLOSED, FROZEN, etc.

    // Note: 'balance' is typically derived from ledger entries.
    // If stored here, it should be treated as a materialized view or cached value,
    // which needs careful management to stay consistent with LedgerEntry changes.
    // For this example, we won't store balance here by default, as it's derived.

    public Account(AccountType accountType, String ownerId) {
        // Call default constructor
        this.accountId = accountEncode(ownerId);;
        this.accountType = accountType;
        this.ownerId = ownerId;
        this.balance = BigDecimal.ZERO;

        //META DATA STUFF//
    }

    public String accountEncode(String owner){
        String in = hash(owner).substring(0, 9);
        return  Base64.getEncoder().encodeToString(in.getBytes());
    }

    private String hash(String in) {
        try {
            // Create a MessageDigest instance for SHA-256
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(in.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }

            return hexString.toString();

        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not found!", e);
        }
    }

    // --- Getters and Setters ---

    public String getAccountId() { return accountId; }

    public AccountType getAccountType() { return accountType; }
    public void setAccountType(AccountType accountType) { this.accountType = accountType; }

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