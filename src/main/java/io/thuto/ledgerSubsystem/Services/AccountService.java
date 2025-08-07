package io.thuto.ledgerSubsystem.Services;

import io.thuto.ledgerSubsystem.Models.Entity.Account;
import io.thuto.ledgerSubsystem.Repository.AccountRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Random;

@Service
public class AccountService {

    private final AccountRepository accountRepository;

    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    /**
     * Creates a new account.
     *
     * @param ownerId  The student or parent attached to account object to save.
     * @return The created account.
     * @throws IllegalArgumentException if an account with the same business accountId already exists.
     */
    public Account createAccount(Account.AccountType accountType,String ownerId, String parentId) {
        String accountId = accountEncode();
        Account account = new Account(accountType, accountId, ownerId, parentId);
        return accountRepository.save(account);
    }

    public String accountEncode(){
        final int MIN = 100000000;
        final int MAX = 999999999;
        Random rand = new Random();
        int in = rand.nextInt(MAX - MIN +1) + MIN;
        String accountId =  "acc-" + in;

        // Ensure accountId is unique
        while (accountRepository.findByAccountId(accountId).isPresent()) {
            in = rand.nextInt(MAX - MIN +1) + MIN;
            accountId =  "acc-" + in;
        }
        return accountId;
    }

    /**
     * Retrieves an account by its business-friendly accountId.
     * @param accountId The business account identifier.
     * @return An Optional containing the Account if found.
     */
    @Cacheable(value = "accountByAccountId", key = "#accountId")
    public Optional<Account> getAccountByAccountId(String accountId) {
        return accountRepository.findByAccountId(accountId);
    }

    /**
     * Updates an existing account's metadata (e.g., balance, status)
     * @param accountId The internal ID of the account to update.
     * @param updatedAccount The account object with updated fields.
     * @return The updated account.
     * @throws NoSuchElementException if the account is not found.
     */

    public Account updateAccount(String accountId, Account updatedAccount) {
        Account existingAccount = accountRepository.findByAccountId(accountId)
                .orElseThrow(() -> new NoSuchElementException("Account not found with ID: " + accountId));

        // Update fields that are allowed to change
        existingAccount.setAccountType(updatedAccount.getAccountType());
        existingAccount.voidsetStatus(updatedAccount.getStatus()); // Use voidsetStatus

        return accountRepository.save(existingAccount);
    }



    /**
     * Updates the status of an account.
     * @param accountId The business account identifier.
     * @param newStatus The new status for the account.
     * @return The updated account.
     * @throws NoSuchElementException if the account is not found.
     */
    @CacheEvict(value = {"accountById", "accountByAccountId"}, allEntries = true) // Safer to clear all account caches on status change
    // Or more granular if possible:
    // @Caching(evict = {
    //    @CacheEvict(value = "accountById", key = "#result.id"),
    //    @CacheEvict(value = "accountByAccountId", key = "#accountId")
    // })
    public Account updateAccountStatus(String accountId, Account.AccountStatus newStatus) {
        Account existingAccount = accountRepository.findByAccountId(accountId)
                .orElseThrow(() -> new NoSuchElementException("Account not found with ID: " + accountId));

        if (existingAccount.getStatus() == newStatus) {
            return existingAccount; // No change needed
        }

        // Add business rules for status transitions if necessary (e.g., cannot go from CLOSED to ACTIVE directly)
        existingAccount.voidsetStatus(newStatus);
        return accountRepository.save(existingAccount);
    }

    /**
     * Deletes an account by its internal ID.
     * In a financial system, accounts are typically soft-deleted or closed, not truly deleted.
     * This method performs a hard delete from Redis, use with caution.
     * @param id The internal ID of the account to delete.
     * @throws NoSuchElementException if the account is not found.
     */
    @CacheEvict(value = {"accountById", "accountByAccountId", "accountBalances", "ledgerEntriesByAccount"}, allEntries = true) // Clear relevant caches
    // Or more granular:
    // @Caching(evict = {
    //    @CacheEvict(value = "accountById", key = "#id"),
    //    @CacheEvict(value = "accountByAccountId", key = "#result.accountId"), // Need to fetch account first
    //    @CacheEvict(value = "accountBalances", key = "#result.accountId"),
    //    @CacheEvict(value = "ledgerEntriesByAccount", key = "#result.accountId", allEntries = true) // Invalidate all paginated lists
    // })
    public void deleteAccount(String id) {
        Account accountToDelete = accountRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Account not found with ID: " + id));
        accountRepository.delete(accountToDelete);
        // might also need to handle related ledger entries (e.g., mark as historical).
    }

}