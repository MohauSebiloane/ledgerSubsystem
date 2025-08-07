package io.thuto.ledgerSubsystem.Services;

import io.thuto.ledgerSubsystem.Models.Entity.Account;
import io.thuto.ledgerSubsystem.Models.Entity.LedgerEntry;
import io.thuto.ledgerSubsystem.Repository.AccountRepository;
import io.thuto.ledgerSubsystem.Repository.LedgerEntryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.BoundSetOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;


@Service
public class LedgerEntryService {
    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final RedisTemplate<String, Object> redisTemplate; // Use RedisTemplate for lower-level ops

    // Constants for Redis keys
    private static final String ACCOUNT_ENTRIES_INDEX_PREFIX = "account:entries:";
    private static final String TRANSACTION_ENTRIES_INDEX_PREFIX = "transaction:entries:";
    private static final String TIMESTAMP_INDEX_ZSET_KEY = "ledger:timestamps"; // Sorted set for timestamps
    public LedgerEntryService(AccountRepository accountRepository, LedgerEntryRepository ledgerEntryRepository, RedisTemplate<String, Object> redisTemplate) {
        this.accountRepository = accountRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.redisTemplate = redisTemplate;
    }

    /**
     * Records a new ledger entry and updates secondary indexes in Redis.
     * @param entry The LedgerEntry object to save.
     * @return The saved LedgerEntry.
     */
    @Transactional // This @Transactional will work for simple Redis operations via RedisTemplate
    // but won't provide full ACID properties across multiple keys like an RDBMS.
    // For true multi-key atomicity, consider Redis scripting (Lua) or client-side transactions (MULTI/EXEC).
    public LedgerEntry recordEntry(LedgerEntry entry) {

        final Account account = this.accountRepository.findByAccountId(entry.getAccountId()).orElseThrow(() -> new IllegalArgumentException("Account not found"));
        if (entry.getAmount().compareTo(BigDecimal.ZERO) <= 0 && entry.getEntryType() != LedgerEntry.EntryType.REVERSAL) {
            throw new IllegalArgumentException("Amount must be positive for non-reversal entries.");
        }
        if (entry.getAmount().compareTo(account.getBalance()) > 0 && (entry.getEntryType() != LedgerEntry.EntryType.REVERSAL
                        && entry.getEntryType() != LedgerEntry.EntryType.DEPOSIT)) {
            throw new IllegalArgumentException("Insuffient Funds");
        }
        if (entry.getTimestamp() == null) {
            entry.setTimestamp(Instant.now());
        }

        LedgerEntry savedEntry = ledgerEntryRepository.save(entry);

        // --- Maintain Secondary Indexes (Crucial for Redis queries) ---

        // 1. Index by AccountId (using a Redis Set to store entry IDs)
        String accountIndexKey = ACCOUNT_ENTRIES_INDEX_PREFIX + savedEntry.getAccountId();
        redisTemplate.opsForSet().add(accountIndexKey, savedEntry.getTransactionId());

        // 2. Index by TransactionId (using a Redis Set to store entry IDs)
        String transactionIndexKey = TRANSACTION_ENTRIES_INDEX_PREFIX + savedEntry.getTransactionId();
        redisTemplate.opsForSet().add(transactionIndexKey, savedEntry.getTransactionId());

        // 3. Index by Timestamp (using a Redis Sorted Set for range queries)
        // Score: epoch milliseconds, Member: entry ID
        redisTemplate.opsForZSet().add(TIMESTAMP_INDEX_ZSET_KEY, savedEntry.getTransactionId(), savedEntry.getTimestamp().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());


        return savedEntry;
    }

    public Optional<LedgerEntry> getEntryByTransactionId(String id) {
        return ledgerEntryRepository.findByTransactionId(id);
    }

    /**
     * Retrieves all ledger entries for a specific account.
     * This uses the manually maintained secondary index.
     * @param accountId The identifier of the account.
     * @param pageable Pagination information (note: pagination might be less efficient for Redis sets).
     * @return A Page of LedgerEntry objects.
     */
    public Page<LedgerEntry> getEntriesByAccountId(String accountId, Pageable pageable) {
        String accountIndexKey = ACCOUNT_ENTRIES_INDEX_PREFIX + accountId;
        BoundSetOperations<String, Object> setOps = redisTemplate.boundSetOps(accountIndexKey);

        // Get all members from the set (entry IDs)
        Set<Object> entryIds = setOps.members();
        if (entryIds == null || entryIds.isEmpty()) {
            return Page.empty(pageable);
        }

        // Fetch each LedgerEntry by its ID
        List<LedgerEntry> entries = entryIds.stream()
                .map(id -> ledgerEntryRepository.findById((String) id))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .sorted(Comparator.comparing(LedgerEntry::getTimestamp).reversed()) // Sort for consistency
                .collect(Collectors.toList());

        // Manual pagination
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), entries.size());
        List<LedgerEntry> paginatedEntries = entries.subList(start, end);

        return new PageImpl<>(paginatedEntries, pageable, entries.size());
    }

    /**
     * Retrieves all ledger entries associated with a specific transaction ID.
     * This uses the manually maintained secondary index.
     * @param transactionId The UUID of the transaction.
     * @return A list of LedgerEntry objects.
     */
    public List<LedgerEntry> getEntriesByTransactionId(String transactionId) {
        String transactionIndexKey = TRANSACTION_ENTRIES_INDEX_PREFIX + transactionId;
        BoundSetOperations<String, Object> setOps = redisTemplate.boundSetOps(transactionIndexKey);

        Set<Object> entryIds = setOps.members();
        if (entryIds == null || entryIds.isEmpty()) {
            return List.of(); // Return empty list
        }

        return entryIds.stream()
                .map(id -> ledgerEntryRepository.findById((String) id))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .sorted(Comparator.comparing(LedgerEntry::getTimestamp))
                .collect(Collectors.toList());
    }

    /**
     * Retrieves ledger entries within a specified date range using a Redis Sorted Set.
     *
     * @param accountId The accountId
     * @param start     The start timestamp (inclusive).
     * @param end       The end timestamp (exclusive).
     * @param pageable  Pagination information.
     * @return A Page of LedgerEntry objects.
     */
    public Page<LedgerEntry> getEntriesByDateRange(String accountId, Instant start, Instant end, Pageable pageable) {
        if (start == null || end == null || start.isAfter(end)) {
            throw new IllegalArgumentException("Invalid date range provided.");
        }

        long startMillis = start.toEpochMilli();
        long endMillis = end.toEpochMilli();

        Set<Object> entryIds = redisTemplate.opsForZSet().rangeByScore(TIMESTAMP_INDEX_ZSET_KEY, startMillis, endMillis);

        if (entryIds == null || entryIds.isEmpty()) {
            return Page.empty(pageable);
        }

        List<LedgerEntry> entries = entryIds.stream()
                .map(id -> ledgerEntryRepository.findById((String) id))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .sorted(Comparator.comparing(LedgerEntry::getTimestamp).reversed()) // Sort explicitly
                .collect(Collectors.toList());

        int startIndex = (int) pageable.getOffset();
        int endIndex = Math.min((startIndex + pageable.getPageSize()), entries.size());
        List<LedgerEntry> paginatedEntries = entries.subList(startIndex, endIndex);

        return new PageImpl<>(paginatedEntries, pageable, entries.size());
    }

    /**
     * Marks an existing ledger entry as REVERSED by creating a new compensating entry.
     * This is a multi-key operation in Redis, so transactional considerations are critical.
     * @param transactionId The ID of the original entry to reverse.
     * @return The newly created reversal LedgerEntry.
     * @throws NoSuchElementException if the original entry is not found.
     * @throws IllegalStateException if the original entry is already reversed or in a state that cannot be reversed.
     */
    // For true atomicity on multi-key ops like this, consider Redis Lua scripting or WATCH/MULTI/EXEC
    @Transactional
    public LedgerEntry reverseEntry(String transactionId) {
        LedgerEntry originalEntry = ledgerEntryRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new NoSuchElementException("Original ledger entry not found with ID: " + transactionId));

        if (originalEntry.getStatus() == LedgerEntry.EntryStatus.REVERSED || originalEntry.getStatus() == LedgerEntry.EntryStatus.FAILED) {
            throw new IllegalStateException("Cannot reverse an entry that is already " + originalEntry.getStatus());
        }

        // Create a new reversal entry
        LedgerEntry reversalEntry = new LedgerEntry();
        reversalEntry.setTransactionId(originalEntry.getTransactionId());
        reversalEntry.setEntryType(LedgerEntry.EntryType.REVERSAL);
        reversalEntry.setAmount(originalEntry.getAmount());
        reversalEntry.setAccountId(originalEntry.getAccountId());
        reversalEntry.setTimestamp(Instant.now());
        reversalEntry.setStatus(LedgerEntry.EntryStatus.CONFIRMED);



        LedgerEntry savedReversalEntry = ledgerEntryRepository.save(reversalEntry);

        originalEntry.setStatus(LedgerEntry.EntryStatus.REVERSED);
        ledgerEntryRepository.save(originalEntry); // Update original entry's status

        // Update secondary indexes for the reversal entry (if applicable, typically not needed for REVERSAL type)
        // or if you want to include reversal entries in account/transaction queries.
        String accountIndexKey = ACCOUNT_ENTRIES_INDEX_PREFIX + savedReversalEntry.getAccountId();
        redisTemplate.opsForSet().add(accountIndexKey, savedReversalEntry.getTransactionId());
        redisTemplate.opsForZSet().add(TIMESTAMP_INDEX_ZSET_KEY, savedReversalEntry.getTransactionId(), savedReversalEntry.getTimestamp().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());


        return savedReversalEntry;
    }

    /**
     * Calculates the current balance for a given account.
     * This method fetches all relevant entries for an account and sums them.
     * @param accountId The identifier of the account.
     */
    public BigDecimal calculateBalance(String accountId) {
        Account account = accountRepository.findByAccountId(accountId).orElseThrow(() -> new IllegalArgumentException("Account not found"));
        Pageable pageable = Pageable.ofSize(Integer.MAX_VALUE);
        LinkedList<LedgerEntry> entries = StreamSupport.stream(
                        getEntriesByAccountId(accountId, pageable).spliterator(), false) // Get all entries for account
                .collect(Collectors.toCollection(LinkedList::new));



        final BigDecimal balance = entries.parallelStream()  //**I might have to atomise this
                .filter(entry -> entry.getStatus() == LedgerEntry.EntryStatus.PENDING && entry.isNew())
                .map(entry -> {
                    switch (entry.getEntryType()){
                        case DEPOSIT:
                        case SAVING:
                            entry.setOld();
                            return entry.getAmount();
                        case PURCHASE:
                        case WITHDRAWAL:
                        case FEE:
                        case REVERSAL :
                            entry.setOld();
                            return entry.getAmount().negate();
                        default:
                            return BigDecimal.ZERO;
                    }
                })
                .reduce(account.getBalance(), BigDecimal::add);

        account.setBalance(balance);

        return balance;
    }

    public void setEntriesAsHistoric(String accountId){
        LinkedList<LedgerEntry> entries = StreamSupport.stream(
                        getEntriesByAccountId(accountId, Pageable.unpaged()).spliterator(), false) // Get all entries for account
                .collect(Collectors.toCollection(LinkedList::new));

        entries.forEach(LedgerEntry::setHistoric);
    }


}