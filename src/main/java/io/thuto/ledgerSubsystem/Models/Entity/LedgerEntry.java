package io.thuto.ledgerSubsystem.Models.Entity;

import java.math.BigDecimal;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.redis.core.RedisHash;



@RedisHash("ledgerEntry")
public class LedgerEntry {
    public enum EntryStatus {PENDING, REVERSED, CONFIRMED, FAILED};
    public enum EntryType {REVERSAL, PURCHASE, SAVING, FEE, WITHDRAWAL, DEPOSIT} //the different types of transaction
    @id private UUID id;
    private String transactionId;
    private String studentId;
    private BigDecimal amount;
    private LocalDateTime timestamp;
    private String accountId;
    private EntryStatus status;
    private EntryType entryType;
    private Map<String, String> metadata;

    public LedgerEntry() {
        this.timestamp = LocalDateTime.from(Instant.now()); // Default to current time on creation
        this.status = EntryStatus.PENDING; // Default status to PENDING
        this.transactionId = String.valueOf(UUID.randomUUID()); // Generate a new UUID by default
    }

    public LedgerEntry(String studentID, LocalDateTime timestamp, float amount, String AccountId) {
        this.id = UUID.fromString(UUID.randomUUID().toString());
        this.studentId = studentID;
        this.id = UUID.fromString(this.studentHash(this.studentId)); // Generate record ID on creation
        // this.timestamp = LocalDateTime.from(Instant.now()); THIS ISN'T GOING TO WORK. IT WILL MAKE SURE THERE ARE CONFLICTS WITH THE TIME A TRANSACTION HAPPENED AND WHAT IS STORED
        this.timestamp = timestamp; // this instead ( it will have to be passed by value)
        this.amount = new BigDecimal(amount);
        this.status = EntryStatus.PENDING;
        this.accountId = AccountId;
        this.transactionId = this.transactionEncode(studentID, this.timestamp,this.entryType);
    }

    private String transactionEncode(String studentID, LocalDateTime timestamp, EntryType entryType) {
        String in = studentID + timestamp.toString() + entryType;
        return Base64.getEncoder().encodeToString(in.getBytes());
    }

    public String TransactionDecode(String out){
        return new String(Base64.getDecoder().decode(out));
    }
    private String studentHash(String studentId) {
        try {
            // Create a MessageDigest instance for SHA-256
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(studentId.getBytes(StandardCharsets.UTF_8));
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



    public String getId() { return id.toString(); }
    public void setId(String id) { this.id = UUID.fromString(id); }

    public String getTransactionId() { return this.transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public EntryType getEntryType() { return this.entryType; }
    public void setEntryType(EntryType entryType) { this.entryType = entryType; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getStudentId() { return this.studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }

    public String getAccountId() { return this.accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }

    public LocalDateTime getTimestamp() { return this.timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public EntryStatus getStatus() { return this.status; }
    public void setStatus(EntryStatus status) { this.status = status; }

    public Map<String, String> getMetadata() { return metadata; }
    public void setMetadata(Map<String, String> metadata) { this.metadata = metadata; }

}
