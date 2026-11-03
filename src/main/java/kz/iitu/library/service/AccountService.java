package kz.iitu.library.service;

import kz.iitu.library.domain.Account;
import kz.iitu.library.domain.AccountStatus;
import kz.iitu.library.repository.AccountRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Lab 9: reading and editing accounts; the transfers themselves are in TransferService. */
@Service
public class AccountService {

    private static final BigDecimal ALICE_START = new BigDecimal("1000.00");
    private static final BigDecimal BOB_START = new BigDecimal("500.00");

    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public List<Account> findAll() {
        return accounts.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public Account find(Long id) {
        return accounts.findById(id).orElseThrow(() -> new AccountNotFoundException(id));
    }

    /**
     * Task D in a web form: the client sends back the version it was shown. If somebody committed
     * in between, the version in the database is higher and the edit is refused with 409 instead
     * of silently overwriting the other change. The version of a managed entity cannot simply be
     * set from outside, so the comparison is explicit; the UPDATE itself still checks @Version.
     */
    @Transactional
    public Account rename(Long id, String ownerName, long expectedVersion) {
        Account account = find(id);
        if (account.getVersion() != expectedVersion) {
            throw new ObjectOptimisticLockingFailureException(Account.class, id);
        }
        account.setOwnerName(ownerName);
        return account;
    }

    /**
     * Puts Alice and Bob back to the balances of V1, so the experiments can be repeated.
     * Through the entities, not an UPDATE statement: their versions grow, as for any other change.
     */
    @Transactional
    public void resetDemoBalances() {
        List<Account> all = accounts.findAllByOrderByIdAsc();
        reset(all, 0, "Alice", ALICE_START);
        reset(all, 1, "Bob", BOB_START);
    }

    private static void reset(List<Account> all, int index, String owner, BigDecimal start) {
        if (all.size() <= index) {
            return;
        }
        Account account = all.get(index);
        account.setOwnerName(owner);
        account.setStatus(AccountStatus.ACTIVE);
        BigDecimal delta = start.subtract(account.getBalance());
        if (delta.signum() > 0) {
            account.credit(delta);
        } else if (delta.signum() < 0) {
            account.debit(delta.negate());
        }
    }
}
