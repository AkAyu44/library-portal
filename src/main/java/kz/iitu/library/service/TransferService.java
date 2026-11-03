package kz.iitu.library.service;

import kz.iitu.library.domain.Account;
import kz.iitu.library.repository.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Lab 9, task A: a transfer is two writes — a debit and a credit — that must happen together or
 * not at all. @Transactional makes the method one database transaction: the proxy opens it before
 * the first line and commits after the last, or rolls back if a RuntimeException leaves the method.
 * The boundary is the service method (one business operation), not the repository and not the controller.
 */
@Service
public class TransferService {

    private final AccountRepository accounts;
    private final TransferAuditService audit;

    public TransferService(AccountRepository accounts, TransferAuditService audit) {
        this.accounts = accounts;
        this.audit = audit;
    }

    /** The method of section 7. */
    @Transactional
    public void transfer(Long fromId, Long toId, BigDecimal amount) {
        Account from = load(fromId);
        Account to = load(toId);
        from.debit(amount);
        to.credit(amount);
        accounts.save(from);
        accounts.save(to);
    }

    /**
     * Test case 3: an unchecked exception after the debit and before the credit. The debit is
     * flushed first, so the UPDATE really reaches PostgreSQL — and is still undone by the rollback.
     */
    @Transactional
    public void transferFailingAfterDebit(Long fromId, Long toId, BigDecimal amount) {
        Account from = load(fromId);
        Account to = load(toId);
        from.debit(amount);
        accounts.saveAndFlush(from);
        throw new SimulatedFailureException("Simulated failure after the debit of " + from.getOwnerName()
                + ", before the credit of " + to.getOwnerName());
    }

    /** Test case 4: the same failure as a checked exception — by default the transaction COMMITS the debit. */
    @Transactional
    public void transferRejectedChecked(Long fromId, Long toId, BigDecimal amount) throws TransferRejectedException {
        Account from = load(fromId);
        Account to = load(toId);
        from.debit(amount);
        accounts.saveAndFlush(from);
        throw new TransferRejectedException("Transfer to " + to.getOwnerName() + " rejected after the debit (checked)");
    }

    /** Test case 4, fixed: rollbackFor adds the checked exception to the rollback rules. */
    @Transactional(rollbackFor = TransferRejectedException.class)
    public void transferRejectedWithRollbackFor(Long fromId, Long toId, BigDecimal amount)
            throws TransferRejectedException {
        Account from = load(fromId);
        Account to = load(toId);
        from.debit(amount);
        accounts.saveAndFlush(from);
        throw new TransferRejectedException("Transfer to " + to.getOwnerName()
                + " rejected after the debit (checked, rollbackFor)");
    }

    /**
     * Task B: the outer method. It transfers, asks the audit bean to write a row with the given
     * propagation, and then fails — after the inner method has returned.
     */
    @Transactional
    public void transferAuditThenFail(Long fromId, Long toId, BigDecimal amount, Propagation inner, String marker) {
        transfer(fromId, toId, amount);      // self-call: no proxy, simply part of this transaction
        switch (inner) {
            case REQUIRED -> audit.recordRequired(marker);
            case REQUIRES_NEW -> audit.recordRequiresNew(marker);
            default -> throw new IllegalArgumentException("Only REQUIRED and REQUIRES_NEW are compared, not " + inner);
        }
        throw new SimulatedFailureException("Outer transaction fails after the audit record (" + inner + ")");
    }

    private Account load(Long id) {
        return accounts.findById(id).orElseThrow(() -> new AccountNotFoundException(id));
    }
}
