package kz.iitu.library.transaction;

import kz.iitu.library.domain.Account;
import kz.iitu.library.repository.TransferAuditRepository;
import kz.iitu.library.service.AccountService;
import kz.iitu.library.service.TransferAuditService;
import kz.iitu.library.service.TransferService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lab 9, tasks A and B: runs a transactional service method, catches what it throws and compares
 * the balances read before and after in separate transactions — so the report shows what was
 * really committed, not what the failed method had in memory.
 * This class is not @Transactional itself: each call below is its own transaction through the proxy.
 */
@Component
public class TransactionLab {

    private static final BigDecimal PROPAGATION_AMOUNT = new BigDecimal("10.00");

    private final TransferService transfers;
    private final AccountService accounts;
    private final TransferAuditService audit;
    private final TransferAuditRepository audits;

    public TransactionLab(TransferService transfers, AccountService accounts,
                          TransferAuditService audit, TransferAuditRepository audits) {
        this.transfers = transfers;
        this.accounts = accounts;
        this.audit = audit;
        this.audits = audits;
    }

    /** Task A: one of the four test cases. */
    public LabReport transfer(Long fromId, Long toId, BigDecimal amount, TransferMode mode) {
        List<String> steps = new ArrayList<>();
        Map<String, BigDecimal> before = balances(fromId, toId);
        steps.add("Before: " + before);
        steps.add("Call: " + mode + " — " + mode.getDescription() + ", amount " + amount);
        String error = null;
        try {
            switch (mode) {
                case NORMAL -> transfers.transfer(fromId, toId, amount);
                case FAIL_AFTER_DEBIT -> transfers.transferFailingAfterDebit(fromId, toId, amount);
                case CHECKED_EXCEPTION -> transfers.transferRejectedChecked(fromId, toId, amount);
                case CHECKED_WITH_ROLLBACK_FOR -> transfers.transferRejectedWithRollbackFor(fromId, toId, amount);
            }
            steps.add("The method returned normally: the proxy committed the transaction");
        } catch (Exception e) {
            error = e.getClass().getSimpleName();
            steps.add("Thrown: " + error + ": " + e.getMessage());
        }
        Map<String, BigDecimal> after = balances(fromId, toId);
        steps.add("After (read in a new transaction): " + after);
        return new LabReport("Task A · " + mode, verdict(before, after, error), steps);
    }

    private static String verdict(Map<String, BigDecimal> before, Map<String, BigDecimal> after, String error) {
        BigDecimal totalBefore = before.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalAfter = after.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (before.equals(after)) {
            return "ROLLED BACK — neither balance changed" + (error == null ? "" : " (" + error + ")");
        }
        if (totalBefore.compareTo(totalAfter) != 0) {
            return "PARTIAL COMMIT — the debit was committed without the credit: "
                    + totalBefore.subtract(totalAfter) + " disappeared (" + error + ")";
        }
        return "COMMITTED — both balances changed, the total " + totalAfter + " is unchanged";
    }

    /** Task B: the outer transaction fails after the inner method has written the audit row. */
    public LabReport propagation(Propagation inner) {
        List<Account> pair = demoPair();
        Long fromId = pair.get(0).getId();
        Long toId = pair.get(1).getId();
        String marker = "transfer " + PROPAGATION_AMOUNT + " " + inner + " #"
                + UUID.randomUUID().toString().substring(0, 8);

        List<String> steps = new ArrayList<>();
        Map<String, BigDecimal> before = balances(fromId, toId);
        steps.add("Before: " + before + ", audit rows with this marker: " + audits.countByMessage(marker));
        steps.add("Outer @Transactional(REQUIRED): transfer " + PROPAGATION_AMOUNT + ", then the inner audit with "
                + inner + ", marker \"" + marker + "\"");
        try {
            transfers.transferAuditThenFail(fromId, toId, PROPAGATION_AMOUNT, inner, marker);
        } catch (RuntimeException e) {
            steps.add("The outer method threw after the inner one returned: " + e.getMessage() + " -> rollback");
        }
        long kept = audits.countByMessage(marker);
        Map<String, BigDecimal> after = balances(fromId, toId);
        steps.add("After: " + after + ", audit rows with this marker: " + kept);

        String verdict = kept > 0
                ? "Audit row KEPT, transfer rolled back — " + inner
                  + " committed its own transaction before the outer one failed"
                : "Audit row ROLLED BACK together with the transfer — " + inner + " joined the outer transaction";
        return new LabReport("Task B · " + inner, verdict, steps);
    }

    /** Optional extension of task B: MANDATORY called without a transaction. */
    public LabReport mandatoryWithoutTransaction() {
        List<String> steps = new ArrayList<>();
        steps.add("Call recordMandatory(...) from a class that is not @Transactional");
        String verdict;
        try {
            audit.recordMandatory("mandatory without a transaction");
            verdict = "No exception — unexpected";
        } catch (RuntimeException e) {
            steps.add("Thrown: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            verdict = "MANDATORY refused to run: it only joins an existing transaction and never starts one";
        }
        return new LabReport("Task B · MANDATORY", verdict, steps);
    }

    /** The first two accounts (Alice and Bob after V1) are the pair of every experiment. */
    public List<Account> demoPair() {
        List<Account> all = accounts.findAll();
        if (all.size() < 2) {
            throw new IllegalStateException("Need at least two accounts; V1__create_accounts.sql inserts Alice and Bob");
        }
        return all.subList(0, 2);
    }

    private Map<String, BigDecimal> balances(Long... ids) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        for (Long id : ids) {
            Account account = accounts.find(id);
            result.put(account.getOwnerName(), account.getBalance());
        }
        return result;
    }
}
