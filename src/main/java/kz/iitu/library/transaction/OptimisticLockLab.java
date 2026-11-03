package kz.iitu.library.transaction;

import kz.iitu.library.domain.Account;
import kz.iitu.library.repository.AccountRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Lab 9, task D: the same account loaded in two independent persistence contexts.
 * T1 loads its copy (version 0); T2 (REQUIRES_NEW: a second EntityManager and connection) loads
 * another copy, credits 10.00 and commits — version 1; T1 credits 20.00 to its stale copy and
 * flushes: "update accounts ... where id = ? and version = 0" changes 0 rows, Hibernate throws.
 * Then the safe response: reload the current state and apply the change again.
 */
@Component
public class OptimisticLockLab {

    private static final BigDecimal START = new BigDecimal("100.00");
    private static final BigDecimal FIRST = new BigDecimal("10.00");
    private static final BigDecimal SECOND = new BigDecimal("20.00");

    private final AccountRepository accounts;
    private final TransactionTemplate plain;
    private final TransactionTemplate independent;

    public OptimisticLockLab(AccountRepository accounts, PlatformTransactionManager transactionManager) {
        this.accounts = accounts;
        this.plain = new TransactionTemplate(transactionManager);
        this.independent = new TransactionTemplate(transactionManager);
        this.independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public LabReport run() {
        Long id = plain.execute(status -> accounts.save(new Account("Optimistic probe", START)).getId());
        List<String> steps = new ArrayList<>();
        String[] verdict = new String[1];
        try {
            plain.executeWithoutResult(status -> {
                Account stale = accounts.findById(id).orElseThrow();
                steps.add("T1 loads copy B: " + describe(stale));

                independent.executeWithoutResult(s -> {
                    Account fresh = accounts.findById(id).orElseThrow();
                    fresh.credit(FIRST);
                });
                steps.add("T2 loads copy A, credits " + FIRST + ", COMMIT -> version 1 in the database");

                stale.credit(SECOND);
                steps.add("T1 credits " + SECOND + " to copy B (still version " + stale.getVersion() + ") and flushes");
                try {
                    accounts.flush();
                    verdict[0] = "No conflict — the second update overwrote the first (lost update)";
                } catch (ObjectOptimisticLockingFailureException e) {
                    steps.add("Conflict: " + e.getClass().getSimpleName() + " — "
                            + e.getMostSpecificCause().getMessage());
                    status.setRollbackOnly();
                    verdict[0] = "@Version detected the stale copy: T1 rolled back, T2's +" + FIRST + " is kept";
                }
            });
            steps.add("In the database now: " + plain.execute(s -> describe(accounts.findById(id).orElseThrow())));

            // the safe response: refresh and re-apply — safe here because a credit is computed from fresh data
            plain.executeWithoutResult(status -> accounts.findById(id).orElseThrow().credit(SECOND));
            steps.add("Safe response: reload the current row, credit " + SECOND + " again, COMMIT -> "
                    + plain.execute(s -> describe(accounts.findById(id).orElseThrow())));
        } finally {
            plain.executeWithoutResult(status -> accounts.deleteById(id));
        }
        return new LabReport("Task D · optimistic locking", verdict[0], steps);
    }

    private static String describe(Account account) {
        return "balance " + account.getBalance() + ", version " + account.getVersion();
    }
}
