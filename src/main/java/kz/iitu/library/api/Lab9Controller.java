package kz.iitu.library.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kz.iitu.library.domain.Account;
import kz.iitu.library.domain.TransferAudit;
import kz.iitu.library.repository.TransferAuditRepository;
import kz.iitu.library.service.AccountService;
import kz.iitu.library.transaction.IsolationLab;
import kz.iitu.library.transaction.LabReport;
import kz.iitu.library.transaction.MigrationHistory;
import kz.iitu.library.transaction.OptimisticLockLab;
import kz.iitu.library.transaction.TransactionLab;
import kz.iitu.library.transaction.TransferMode;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Lab 9: one endpoint per task, each returning the timeline of what happened (LabReport).
 * Experiments that change data are POST; a link in the browser can only send GET.
 * The same experiments, with forms and buttons, are on the workbench page /transactions.
 */
@Tag(name = "Lab 9", description = "Transactions: rollback, propagation, isolation, optimistic locking, Flyway")
@RestController
@RequestMapping("/api/lab9")
public class Lab9Controller {

    /** An account as the API shows it: the version is part of it, a client sends it back on PUT. */
    public record AccountView(Long id, String ownerName, BigDecimal balance, String status, Long version) {
        static AccountView of(Account a) {
            return new AccountView(a.getId(), a.getOwnerName(), a.getBalance(), a.getStatus().name(), a.getVersion());
        }
    }

    public record AuditView(Long id, String message, String propagation, Instant createdAt) {
        static AuditView of(TransferAudit a) {
            return new AuditView(a.getId(), a.getMessage(), a.getPropagation(), a.getCreatedAt());
        }
    }

    /** PUT body: the new owner and the version the client read — the optimistic-lock token. */
    public record RenameRequest(@NotBlank @Size(max = 120) String ownerName, @NotNull Long version) { }

    private final AccountService accounts;
    private final TransferAuditRepository audits;
    private final TransactionLab transactions;
    private final IsolationLab isolation;
    private final OptimisticLockLab optimisticLock;
    private final MigrationHistory migrations;

    public Lab9Controller(AccountService accounts, TransferAuditRepository audits, TransactionLab transactions,
                          IsolationLab isolation, OptimisticLockLab optimisticLock, MigrationHistory migrations) {
        this.accounts = accounts;
        this.audits = audits;
        this.transactions = transactions;
        this.isolation = isolation;
        this.optimisticLock = optimisticLock;
        this.migrations = migrations;
    }

    @Operation(summary = "The accounts with their balances and @Version values")
    @GetMapping("/accounts")
    public List<AccountView> accounts() {
        return accounts.findAll().stream().map(AccountView::of).toList();
    }

    @Operation(summary = "Task D in a REST API: rename with the version you read; a stale version answers 409")
    @PutMapping("/accounts/{id}")
    public AccountView rename(@PathVariable Long id, @Valid @RequestBody RenameRequest request) {
        return AccountView.of(accounts.rename(id, request.ownerName(), request.version()));
    }

    @Operation(summary = "Task A: a transfer in one of the four modes (normal, runtime failure, checked, rollbackFor)")
    @PostMapping("/transfer")
    public LabReport transfer(@RequestParam Long from, @RequestParam Long to, @RequestParam BigDecimal amount,
                              @RequestParam(defaultValue = "NORMAL") TransferMode mode) {
        return transactions.transfer(from, to, amount, mode);
    }

    @Operation(summary = "Task B: the outer transaction fails after the inner audit (REQUIRED or REQUIRES_NEW)")
    @PostMapping("/propagation")
    public LabReport propagation(@RequestParam(defaultValue = "REQUIRES_NEW") Propagation inner) {
        return transactions.propagation(inner);
    }

    @Operation(summary = "Task B, extension: a MANDATORY method called without a transaction")
    @PostMapping("/propagation/mandatory")
    public LabReport mandatory() {
        return transactions.mandatoryWithoutTransaction();
    }

    @Operation(summary = "Task B: the last audit rows")
    @GetMapping("/audit")
    public List<AuditView> audit() {
        return audits.findTop10ByOrderByIdDesc().stream().map(AuditView::of).toList();
    }

    @Operation(summary = "Task C: read, concurrent commit, read again, update — at the given isolation level")
    @PostMapping("/isolation")
    public LabReport isolation(@RequestParam(defaultValue = "READ_COMMITTED") Isolation level) {
        return isolation.run(level);
    }

    @Operation(summary = "Task D: two persistence contexts, the stale one fails on @Version")
    @PostMapping("/optimistic-lock")
    public LabReport optimisticLock() {
        return optimisticLock.run();
    }

    @Operation(summary = "Task E: the rows of flyway_schema_history")
    @GetMapping("/migrations")
    public List<MigrationHistory.Migration> migrations() {
        return migrations.applied();
    }

    @Operation(summary = "Puts Alice and Bob back to 1000.00 and 500.00")
    @PostMapping("/reset")
    public List<AccountView> reset() {
        accounts.resetDemoBalances();
        return accounts();
    }
}
