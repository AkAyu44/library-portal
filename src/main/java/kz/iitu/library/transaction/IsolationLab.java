package kz.iitu.library.transaction;

import jakarta.persistence.EntityManager;
import kz.iitu.library.domain.Account;
import kz.iitu.library.repository.AccountRepository;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Lab 9, task C: two independent transactions on the same row, on PostgreSQL.
 * T1 (the isolation level under test) reads the balance; T2 runs with REQUIRES_NEW — the outer
 * transaction is suspended and T2 gets its own connection — adds 50.00 and commits; T1 reads again
 * and finally tries to update the same row. Everything happens in one thread, in a fixed order,
 * so the result is the same on every run (two real threads would need latches for the same order).
 * The experiment works on its own probe account, created before and deleted after.
 */
@Component
public class IsolationLab {

    private static final BigDecimal START = new BigDecimal("100.00");
    private static final BigDecimal CONCURRENT_DELTA = new BigDecimal("50.00");

    private final AccountRepository accounts;
    private final EntityManager entityManager;
    private final PlatformTransactionManager transactionManager;
    private final TransactionTemplate plain;

    public IsolationLab(AccountRepository accounts, EntityManager entityManager,
                        PlatformTransactionManager transactionManager) {
        this.accounts = accounts;
        this.entityManager = entityManager;
        this.transactionManager = transactionManager;
        this.plain = new TransactionTemplate(transactionManager);
    }

    public LabReport run(Isolation isolation) {
        if (isolation == Isolation.DEFAULT) {
            throw new IllegalArgumentException("Choose an explicit level: READ_COMMITTED, REPEATABLE_READ or SERIALIZABLE");
        }
        Long id = plain.execute(status -> accounts.save(new Account("Isolation probe", START)).getId());
        List<String> steps = new ArrayList<>();
        String[] verdict = new String[1];
        try {
            TransactionTemplate t1 = new TransactionTemplate(transactionManager);
            t1.setIsolationLevel(isolation.value());
            TransactionTemplate t2 = new TransactionTemplate(transactionManager);
            t2.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            t2.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

            t1.executeWithoutResult(status -> {
                // proof that the level reached the connection, asked from PostgreSQL itself
                steps.add("T1 begins, PostgreSQL reports transaction_isolation = " + currentIsolation());
                BigDecimal first = accounts.balanceOf(id);
                steps.add("T1 first read: balance = " + first);

                t2.executeWithoutResult(s -> accounts.addToBalance(id, CONCURRENT_DELTA));
                steps.add("T2 (REQUIRES_NEW, own connection): balance + " + CONCURRENT_DELTA + ", COMMIT");

                BigDecimal second = accounts.balanceOf(id);
                boolean repeatable = first.compareTo(second) == 0;
                steps.add("T1 second read: balance = " + second + (repeatable
                        ? " — the same value: T1 still reads its snapshot"
                        : " — a different value: non-repeatable read"));

                try {
                    accounts.addToBalance(id, BigDecimal.ONE);
                    steps.add("T1 updates the same row (+1.00): accepted, works on the committed value");
                    verdict[0] = (repeatable ? "Repeatable" : "Non-repeatable read") + "; the UPDATE was accepted";
                } catch (ConcurrencyFailureException e) {
                    steps.add("T1 updates the same row (+1.00): " + e.getClass().getSimpleName() + " — "
                            + e.getMostSpecificCause().getMessage().lines().findFirst().orElse(""));
                    status.setRollbackOnly();
                    verdict[0] = (repeatable ? "Repeatable" : "Non-repeatable read")
                            + "; the UPDATE was refused — T1 must be retried as a whole";
                }
            });
            steps.add("Final balance in the database: " + plain.execute(s -> accounts.balanceOf(id)));
        } finally {
            plain.executeWithoutResult(status -> accounts.deleteById(id));
        }
        return new LabReport("Task C · " + isolation + " on PostgreSQL", verdict[0], steps);
    }

    private Object currentIsolation() {
        return entityManager.createNativeQuery("show transaction_isolation").getSingleResult();
    }
}
