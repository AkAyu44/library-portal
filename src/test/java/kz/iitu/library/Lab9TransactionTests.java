package kz.iitu.library;

import kz.iitu.library.domain.Account;
import kz.iitu.library.repository.AccountRepository;
import kz.iitu.library.repository.TransferAuditRepository;
import kz.iitu.library.service.AccountService;
import kz.iitu.library.service.SimulatedFailureException;
import kz.iitu.library.service.TransferAuditService;
import kz.iitu.library.service.TransferRejectedException;
import kz.iitu.library.service.TransferService;
import kz.iitu.library.transaction.IsolationLab;
import kz.iitu.library.transaction.LabReport;
import kz.iitu.library.transaction.MigrationHistory;
import kz.iitu.library.transaction.OptimisticLockLab;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 9 against PostgreSQL (database springlab_test). Unlike the lab 8 tests these are NOT
 * @Transactional: a test transaction around them would swallow every commit and rollback that is
 * being checked. Each test therefore puts Alice and Bob back to 1000.00 / 500.00 first.
 */
@SpringBootTest
@AutoConfigureMockMvc
@LegacyLabAdmin
class Lab9TransactionTests {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    @Autowired TransferService transfers;
    @Autowired TransferAuditService audit;
    @Autowired AccountService accountService;
    @Autowired AccountRepository accounts;
    @Autowired TransferAuditRepository audits;
    @Autowired IsolationLab isolation;
    @Autowired OptimisticLockLab optimisticLock;
    @Autowired MigrationHistory migrations;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired MockMvc mvc;

    Long alice;
    Long bob;

    @BeforeEach
    void resetBalances() {
        accountService.resetDemoBalances();
        alice = accounts.findByOwnerName("Alice").orElseThrow().getId();
        bob = accounts.findByOwnerName("Bob").orElseThrow().getId();
    }

    private BigDecimal balance(Long id) {
        return accounts.findById(id).orElseThrow().getBalance();
    }

    @Test
    @DisplayName("task A.1: 100.00 from Alice to Bob — Alice 900.00, Bob 600.00")
    void transferMovesMoney() {
        transfers.transfer(alice, bob, HUNDRED);

        assertThat(balance(alice)).isEqualByComparingTo("900.00");
        assertThat(balance(bob)).isEqualByComparingTo("600.00");
    }

    @Test
    @DisplayName("task A.2: more than Alice has — fails, neither balance changes")
    void insufficientFundsChangesNothing() {
        assertThatThrownBy(() -> transfers.transfer(alice, bob, new BigDecimal("5000.00")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient funds");

        assertThat(balance(alice)).isEqualByComparingTo("1000.00");
        assertThat(balance(bob)).isEqualByComparingTo("500.00");
    }

    @Test
    @DisplayName("task A.3: a RuntimeException after the flushed debit rolls the debit back")
    void runtimeExceptionRollsBack() {
        assertThatThrownBy(() -> transfers.transferFailingAfterDebit(alice, bob, HUNDRED))
                .isInstanceOf(SimulatedFailureException.class);

        assertThat(balance(alice)).isEqualByComparingTo("1000.00");
        assertThat(balance(bob)).isEqualByComparingTo("500.00");
    }

    @Test
    @DisplayName("task A.4: a checked exception COMMITS the debit by default — 100.00 disappears")
    void checkedExceptionCommitsByDefault() {
        assertThatThrownBy(() -> transfers.transferRejectedChecked(alice, bob, HUNDRED))
                .isInstanceOf(TransferRejectedException.class);

        assertThat(balance(alice)).isEqualByComparingTo("900.00");
        assertThat(balance(bob)).isEqualByComparingTo("500.00");
    }

    @Test
    @DisplayName("task A.4: rollbackFor = TransferRejectedException rolls the checked case back")
    void rollbackForRollsBackCheckedException() {
        assertThatThrownBy(() -> transfers.transferRejectedWithRollbackFor(alice, bob, HUNDRED))
                .isInstanceOf(TransferRejectedException.class);

        assertThat(balance(alice)).isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("task B: inner REQUIRED joins the outer transaction — the audit row is rolled back too")
    void requiredAuditIsRolledBack() {
        String marker = "required " + UUID.randomUUID();
        assertThatThrownBy(() -> transfers.transferAuditThenFail(alice, bob, BigDecimal.TEN, Propagation.REQUIRED, marker))
                .isInstanceOf(SimulatedFailureException.class);

        assertThat(audits.countByMessage(marker)).isZero();
        assertThat(balance(alice)).isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("task B: inner REQUIRES_NEW commits on its own — the audit row survives the outer rollback")
    void requiresNewAuditSurvives() {
        String marker = "requires new " + UUID.randomUUID();
        assertThatThrownBy(() -> transfers.transferAuditThenFail(alice, bob, BigDecimal.TEN, Propagation.REQUIRES_NEW, marker))
                .isInstanceOf(SimulatedFailureException.class);

        assertThat(audits.countByMessage(marker)).isEqualTo(1);
        assertThat(balance(alice)).isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("task B, extension: MANDATORY without a caller's transaction throws")
    void mandatoryNeedsATransaction() {
        assertThatThrownBy(() -> audit.recordMandatory("no transaction"))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    @DisplayName("task C: READ_COMMITTED sees the concurrent commit on the second read")
    void readCommittedSeesTheChange() {
        LabReport report = isolation.run(Isolation.READ_COMMITTED);

        assertThat(report.steps()).anyMatch(s -> s.contains("transaction_isolation = read committed"))
                .anyMatch(s -> s.contains("second read: balance = 150.00"));
        assertThat(report.verdict()).startsWith("Non-repeatable read");
    }

    @Test
    @DisplayName("task C: REPEATABLE_READ on PostgreSQL keeps the snapshot and refuses the later UPDATE")
    void repeatableReadKeepsTheSnapshot() {
        LabReport report = isolation.run(Isolation.REPEATABLE_READ);

        assertThat(report.steps()).anyMatch(s -> s.contains("transaction_isolation = repeatable read"))
                .anyMatch(s -> s.contains("second read: balance = 100.00"))
                .anyMatch(s -> s.contains("could not serialize access"));
        assertThat(report.verdict()).startsWith("Repeatable");
    }

    @Test
    @DisplayName("task D: the stale copy fails on @Version, the first update stays")
    void staleCopyFails() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        Long id = tx.execute(s -> accounts.save(new Account("Test probe", HUNDRED)).getId());
        try {
            Account first = tx.execute(s -> accounts.findById(id).orElseThrow());   // detached copy, version 0
            Account second = tx.execute(s -> accounts.findById(id).orElseThrow());  // another detached copy

            first.credit(BigDecimal.TEN);
            tx.executeWithoutResult(s -> accounts.save(first));                     // version 0 -> 1
            second.credit(new BigDecimal("20.00"));

            assertThatThrownBy(() -> tx.executeWithoutResult(s -> accounts.save(second)))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);
            Account stored = accounts.findById(id).orElseThrow();
            assertThat(stored.getBalance()).isEqualByComparingTo("110.00");
            assertThat(stored.getVersion()).isEqualTo(1L);
        } finally {
            accounts.deleteById(id);
        }
    }

    @Test
    @DisplayName("task D: the experiment reports the conflict and the safe re-apply")
    void optimisticLockExperiment() {
        LabReport report = optimisticLock.run();

        assertThat(report.verdict()).contains("@Version detected the stale copy");
        assertThat(report.steps()).anyMatch(s -> s.contains("where id=? and version=?"))
                .anyMatch(s -> s.contains("balance 110.00, version 1"))
                .anyMatch(s -> s.contains("balance 130.00, version 2"));
    }

    @Test
    @DisplayName("task D in the API: PUT with a stale version answers 409 problem+json")
    void staleVersionIs409() throws Exception {
        long current = accounts.findById(alice).orElseThrow().getVersion();
        // a real change: an unchanged name is not dirty, Hibernate would skip the UPDATE and the version
        String body = "{\"ownerName\":\"%s\",\"version\":%d}";

        mvc.perform(put("/api/lab9/accounts/{id}", alice).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted("Alice (first tab)", current)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(current + 1));
        mvc.perform(put("/api/lab9/accounts/{id}", alice).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted("Alice (second tab)", current)))      // the old version, now stale
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Concurrent modification"));
    }

    @Test
    @DisplayName("task E: Flyway applied V1..V7 to the empty test schema, all successful")
    void migrationsAreApplied() {
        // lab 10 added V6 (users and roles) and V7 (remember-me), lab 12 added V8 (tasks), lab 13 added V9 (reviews)
        // as new files; V1..V5 are untouched
        assertThat(migrations.applied())
                .extracting(MigrationHistory.Migration::version)
                .containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9");
        assertThat(migrations.applied()).allMatch(MigrationHistory.Migration::success);
    }
}
