package io.thuto.ledgerSubsystem.Models.Entity;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.annotation.Id; // Spring Data specific Id annotation
import org.springframework.data.redis.core.RedisHash; // Annotation for RedisHash mapping
import java.io.Serializable; // Crucial for Redis serialization






@RedisHash("ledgerEntry")
public class LedgerEntry {
    public enum EntryStatus {PENDING, REVERSED, CONFIRMED, FAILED};
    public enum EntryType {REVERSAL, PAYMENT, REWARD, FEE, TRANSFER_IN, TRANSFER_OUT} //the different types of transaction
    @id private UUID id;
    private String transactionId;
    private String studentId;
    private Money amount;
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

    public LedgerEntry(String studentID, LocalDateTime timestamp, float AMOUNT, String AccountId) {
        this.id = UUID.fromString(UUID.randomUUID().toString());
        this.studentId = studentID;
        this.id = UUID.fromString(this.studentHash(this.studentId)); // Generate record ID on creation
        // this.timestamp = LocalDateTime.from(Instant.now()); THIS ISN'T GOING TO WORK. CREATING THIS MAKE SURE THERE ARE CONFLICTS WITH THE TIME A TRANSACTION HAPPENED AND WHAT IS STORED
        this.timestamp = timestamp; // this instead ( it will have to be passed by value)
        this.amount = new Money(AMOUNT < 0 ? (int)(Math.ceil(AMOUNT)) : (int)(Math.floor(AMOUNT)), (int) (Math.abs(AMOUNT % 1) * 100)); //uses the float AMOUNT to initailise money record object;
        this.status = EntryStatus.PENDING;
        this.accountId = AccountId;
        this.transactionId = this.transactionEncode(studentID, this.timestamp,this.entryType);
    }

    private String transactionEncode(String studentID, LocalDateTime timestamp, EntryType entryType) {
    }

    private String studentHash(String studentId) {
    }



    public String getId() { return id.toString(); }
    public void setId(String id) { this.id = UUID.fromString(id); }

    public String getTransactionId() { return this.transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public EntryType getEntryType() { return this.entryType; }
    public void setEntryType(EntryType entryType) { this.entryType = entryType; }

    public float getAmount() {
        final float amount = this.amount.whole() + ((float) this.amount.cents() /100);
        return amount;
    }
    public Money getAmountObj() {
        return this.amount;
    }

    public void setAmount(float AMOUNT) {
        this.amount = new Money(AMOUNT < 0 ? (int)(Math.ceil(AMOUNT)) : (int)(Math.floor(AMOUNT)), (int) (Math.abs(AMOUNT % 1) * 100));
    }

    public void negate() {
       setAmount(-1*getAmount());
    }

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



    record Money(int whole, int cents){
    }
}
