package kz.iitu.library.service;

import kz.iitu.library.domain.TransferAudit;
import kz.iitu.library.repository.TransferAuditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lab 9, task B: the inner methods of the propagation experiment. They live in their own bean on
 * purpose: @Transactional works through a proxy, and a call from TransferService to a method of the
 * same class (this.record...) would bypass the proxy and ignore the propagation setting.
 */
@Service
public class TransferAuditService {

    private final TransferAuditRepository audits;

    public TransferAuditService(TransferAuditRepository audits) {
        this.audits = audits;
    }

    /** Joins the caller's transaction: the row commits or rolls back together with the caller. */
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordRequired(String message) {
        audits.save(new TransferAudit(message, "REQUIRED"));
    }

    /**
     * Suspends the caller's transaction and runs in a new one on a second connection; when this
     * method returns, the row is already committed, whatever happens to the caller afterwards.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordRequiresNew(String message) {
        audits.save(new TransferAudit(message, "REQUIRES_NEW"));
    }

    /** Refuses to start a transaction of its own: without a caller's transaction it throws. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordMandatory(String message) {
        audits.save(new TransferAudit(message, "MANDATORY"));
    }
}
