package io.thuto.ledgerSubsystem.Repository;

import io.thuto.ledgerSubsystem.Models.Entity.LedgerEntry;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository

public interface LedgerEntryRepository extends CrudRepository<LedgerEntry, String> { // Key type is String


    // Spring Data Redis offers basic query derivation but is limited.
    // For more complex queries (like by accountId or date range), you'll often need to implement
    // custom methods in the service layer using RedisTemplate.

    // Example of a derived query (Spring Data Redis can sometimes infer this for simple fields)
    Optional<LedgerEntry> findByTransactionId(String transactionId);

    // findByAccountId is NOT directly supported by Spring Data Redis's default query derivation
    // for fields that are not the @Id. You'd need to build secondary indexes for this.
    List<LedgerEntry> findByAccountId(String accountId); // This won't work out of the box with RedisHash
}


//*COME BACK TO THIS. THIS IS GEMINI'S CODE. it is meant to help with queries, but I want to read up on it first*
