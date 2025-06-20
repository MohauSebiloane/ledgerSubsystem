package io.thuto.ledgerSubsystem.Controllers;

import io.thuto.ledgerSubsystem.Models.Entity.LedgerEntry;
import io.thuto.ledgerSubsystem.Services.LedgerEntryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException; // For more descriptive error responses

import jakarta.validation.Valid;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@RestController
@RequestMapping("/api/ledger/entries")
public class LedgerEntryController {

    private final LedgerEntryService ledgerEntryService;


    public LedgerEntryController(LedgerEntryService ledgerEntryService) {
        this.ledgerEntryService = ledgerEntryService;
    }

    /**
     * Endpoint to record a new ledger entry.
     * @param entry The LedgerEntry object sent in the request body.
     * @return ResponseEntity with the created LedgerEntry and HTTP status 201.
     */
    @PostMapping
    public ResponseEntity<LedgerEntry> recordEntry(@Valid @RequestBody LedgerEntry entry) {
        // @Valid triggers validation based on annotations in the LedgerEntry model
        // @RequestBody maps the JSON request body to a LedgerEntry object
        LedgerEntry savedEntry = ledgerEntryService.recordEntry(entry);
        return new ResponseEntity<>(savedEntry, HttpStatus.CREATED); // 201 Created
    }

    /**
     * Endpoint to retrieve a single ledger entry by its ID.
     * @param id The ID (String) of the ledger entry.
     * @return ResponseEntity with the LedgerEntry and HTTP status 200, or 404 if not found.
     */
    @GetMapping("/{id}")
    public ResponseEntity<LedgerEntry> getEntryById(@PathVariable String id) {
        // @PathVariable extracts the 'id' from the URL path
        return ledgerEntryService.getEntryById(id)
                .map(entry -> new ResponseEntity<>(entry, HttpStatus.OK)) // 200 OK
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ledger entry not found with ID: " + id)); // 404 Not Found
    }

    /**
     * Endpoint to retrieve all ledger entries for a specific account, with pagination.
     * @param accountId The identifier of the account.
     * @param page The page number (default 0).
     * @param size The number of entries per page (default 10).
     * @return ResponseEntity with a Page of LedgerEntry objects and HTTP status 200.
     */
    @GetMapping("/account/{accountId}")
    public ResponseEntity<Page<LedgerEntry>> getEntriesByAccountId(
            @PathVariable String accountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        // @RequestParam extracts query parameters (e.g., /api/ledger/entries/account/ACC123?page=1&size=5)
        Pageable pageable = PageRequest.of(page, size);
        Page<LedgerEntry> entries = ledgerEntryService.getEntriesByAccountId(accountId, pageable);
        return new ResponseEntity<>(entries, HttpStatus.OK);
    }

    /**
     * Endpoint to retrieve all ledger entries associated with a specific transaction ID.
     * @param transactionId The UUID of the transaction.
     * @return ResponseEntity with a list of LedgerEntry objects and HTTP status 200, or 404 if none found.
     */
    @GetMapping("/transaction/{transactionId}")
    public ResponseEntity<List<LedgerEntry>> getEntriesByTransactionId(@PathVariable String transactionId) {
        List<LedgerEntry> entries = ledgerEntryService.getEntriesByTransactionId(transactionId);
        if (entries.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No ledger entries found for transaction ID: " + transactionId);
        }
        return new ResponseEntity<>(entries, HttpStatus.OK);
    }

    /**
     * Endpoint to retrieve ledger entries for an account within a specified date range, with pagination.
     * @param accountId The ID of the account.
     * @param startStr The start timestamp string (ISO-8601 format, e.g., "2023-01-01T00:00:00Z").
     * @param endStr The end timestamp string (ISO-8601 format).
     * @param page The page number.
     * @param size The number of entries per page.
     * @return ResponseEntity with a Page of LedgerEntry objects and HTTP status 200.
     */
    @GetMapping("/account/{accountId}/range")
    public ResponseEntity<Page<LedgerEntry>> getEntriesByDateRange(
            @PathVariable String accountId,
            @RequestParam String startStr,
            @RequestParam String endStr,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        try {
            Instant start = Instant.parse(startStr);
            Instant end = Instant.parse(endStr);
            Pageable pageable = PageRequest.of(page, size);
            Page<LedgerEntry> entries = ledgerEntryService.getEntriesByDateRange(accountId, start, end, pageable);
            return new ResponseEntity<>(entries, HttpStatus.OK);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date format. Use ISO-8601 (e.g., '1970-01-31T00:00:00Z').", e);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }


    /**
     * Endpoint to reverse an existing ledger entry. This creates a new compensating entry.
     * @param id The ID (String) of the original entry to reverse.
     * @param reason The reason for the reversal.
     * @return ResponseEntity with the newly created reversal LedgerEntry and HTTP status 201.
     */
    @PostMapping("/{id}/reverse")
    public ResponseEntity<LedgerEntry> reverseEntry(
            @PathVariable String id,
            @RequestParam String reason) {
        try {
            LedgerEntry reversalEntry = ledgerEntryService.reverseEntry(id, reason);
            return new ResponseEntity<>(reversalEntry, HttpStatus.CREATED); // 201 Created
        } catch (NoSuchElementException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e); // 404 Not Found
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e); // 400 Bad Request
        } catch (Exception e) {
            // Catch any other unexpected exceptions and return a generic 500 error
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred during reversal.", e);
        }
    }

    /**
     * Endpoint to calculate the current balance for a given account.
     * @param accountId The identifier of the account.
     * @return ResponseEntity with the calculated balance and HTTP status 200.
     */
    @GetMapping("/account/{accountId}/balance")
    public ResponseEntity<BigDecimal> getAccountBalance(@PathVariable String accountId) {
        BigDecimal balance = ledgerEntryService.calculateBalance(accountId);
        return new ResponseEntity<>(balance, HttpStatus.OK);
    }
}