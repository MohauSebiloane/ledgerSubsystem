package io.thuto.ledgerSubsystem.Repository;

import io.thuto.ledgerSubsystem.Models.Entity.Account;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AccountRepository extends CrudRepository<Account, String> { // AccountId type is String

    Optional<Account> findByAccountId(String accountId);

    // You could add methods like:
    // List<Account> findByOwnerId(String ownerId);
    // List<Account> findByAccountType(AccountType accountType);
}

//AGAIN THIS IS GEMINI. ILL HAVE TO IMPLEMENT IT