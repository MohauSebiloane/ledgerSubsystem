package io.thuto.ledgerSubsystem.Controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.thuto.ledgerSubsystem.Models.Entity.Account;
import io.thuto.ledgerSubsystem.Models.Entity.LedgerEntry;
import io.thuto.ledgerSubsystem.Services.AccountService;
import io.thuto.ledgerSubsystem.Services.LedgerEntryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/ledger/entries")
@Tag(name = "Ledger Entry Management", description = "APIs for recording, retrieving, and managing ledger entries.")
public class LedgerEntryController {

    private final LedgerEntryService ledgerEntryService;
    private final AccountService accountService;

    public LedgerEntryController(LedgerEntryService ledgerEntryService, AccountService accountService) {
        this.ledgerEntryService = ledgerEntryService;
        this.accountService = accountService;
    }

    @Operation(summary = "Record a new ledger entry", description = "Creates and saves a new ledger entry. Validation rules on the LedgerEntry model are enforced.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Entry successfully recorded",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = LedgerEntry.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request body", content = @Content)
    })
    @PostMapping
    public ResponseEntity<LedgerEntry> recordEntry(@Valid @RequestBody LedgerEntry entry) {
        LedgerEntry savedEntry = ledgerEntryService.recordEntry(entry);
        return new ResponseEntity<>(savedEntry, HttpStatus.CREATED);
    }

    @Operation(summary = "Get all entries for an account", description = "Retrieves a paginated list of all ledger entries for a specific account.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved entries",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = Page.class)))
    })
    @GetMapping("/account/{accountId}")
    public ResponseEntity<Page<LedgerEntry>> getEntriesByAccountId(
            @Parameter(description = "Identifier of the account to retrieve entries for.", required = true) @PathVariable String accountId,
            @Parameter(description = "The page number to retrieve (0-indexed).") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "The number of entries per page.") @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<LedgerEntry> entries = ledgerEntryService.getEntriesByAccountId(accountId, pageable);
        return new ResponseEntity<>(entries, HttpStatus.OK);
    }

    @Operation(summary = "Get all entries for a transaction", description = "Retrieves all ledger entries (typically a debit and a credit) associated with a single transaction ID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved entries"),
            @ApiResponse(responseCode = "404", description = "No entries found for the given transaction ID", content = @Content)
    })
    @GetMapping("/transaction/{transactionId}")
    public ResponseEntity<List<LedgerEntry>> getEntriesByTransactionId(
            @Parameter(description = "The unique ID of the transaction.", required = true) @PathVariable String transactionId) {
        List<LedgerEntry> entries = ledgerEntryService.getEntriesByTransactionId(transactionId);
        if (entries.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No ledger entries found for transaction ID: " + transactionId);
        }
        return new ResponseEntity<>(entries, HttpStatus.OK);
    }

    @Operation(summary = "Get account entries within a date range", description = "Retrieves a paginated list of ledger entries for an account between a start and end date.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved entries"),
            @ApiResponse(responseCode = "400", description = "Invalid date format provided", content = @Content)
    })
    @GetMapping("/account/{accountId}/range")
    public ResponseEntity<Page<LedgerEntry>> getEntriesByDateRange(
            @Parameter(description = "Identifier of the account.", required = true) @PathVariable String accountId,
            @Parameter(description = "Start timestamp in ISO-8601 format (e.g., '2025-07-21T00:00:00Z').", required = true) @RequestParam String startStr,
            @Parameter(description = "End timestamp in ISO-8601 format.", required = true) @RequestParam String endStr,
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
        }
    }

    @Operation(summary = "Reverse a ledger entry", description = "Creates a new, compensating ledger entry to reverse an existing one. The original entry is marked as reversed.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Reversal entry created successfully"),
            @ApiResponse(responseCode = "400", description = "Entry cannot be reversed (e.g., already reversed)", content = @Content),
            @ApiResponse(responseCode = "404", description = "Original entry not found", content = @Content),
            @ApiResponse(responseCode = "500", description = "An unexpected error occurred", content = @Content)
    })
    @PostMapping("/{id}/reverse")
    public ResponseEntity<LedgerEntry> reverseEntry(
            @Parameter(description = "The unique ID of the original ledger entry to reverse.", required = true) @PathVariable String id) {
        try {
            LedgerEntry reversalEntry = ledgerEntryService.reverseEntry(id);
            return new ResponseEntity<>(reversalEntry, HttpStatus.CREATED);
        } catch (NoSuchElementException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred during reversal.", e);
        }
    }

    @Operation(summary = "Calculate the current balance for an account", description = "Retrieves the calculated balance for account")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully calculated balance",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = BigDecimal.class)))
    })
    @GetMapping("/account/{accountId}/balance")
    public ResponseEntity<BigDecimal> getAccountBalance(
            @Parameter(description = "Identifier of the account.", required = true) @PathVariable String accountId) {
        ledgerEntryService.calculateBalance(accountId);// temporary.
        return accountService.getAccountByAccountId(accountId)
                .map(account -> new ResponseEntity<>(account.getBalance(), HttpStatus.OK))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found with internal ID: " + accountId));
        }

    @PostMapping("/account/{ownerId}/createAccount")
    public ResponseEntity<String> createAccount(
            @Parameter(description = "Identifier of the owner of the account.", required = true) @PathVariable String ownerId,
            @Parameter(description = "Identifier of the parent associated with the account.", required = true) @RequestParam String parentId,
            @Parameter(description = "Type of the account.", required = true) @RequestParam Account.AccountType accountType) {
        Account account = accountService.createAccount(accountType, ownerId, parentId);
        return new ResponseEntity<>(account.getAccountId(), HttpStatus.OK);
    }

    @PostMapping("/account/{ownerId}/deleteAccount")
    public ResponseEntity<String> deleteAccount(
        @Parameter(description = "Identifier of the account.", required = true) @PathVariable String accountId) {
        accountService.deleteAccount(accountId);
        ledgerEntryService.setEntriesAsHistoric(accountId);
        return new ResponseEntity<>(HttpStatus.OK);
    }
}