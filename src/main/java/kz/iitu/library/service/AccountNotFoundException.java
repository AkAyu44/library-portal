package kz.iitu.library.service;

/** Lab 9: the account counterpart of BookNotFoundException; ApiExceptionHandler turns it into 404. */
public class AccountNotFoundException extends RuntimeException {

    private final long id;

    public AccountNotFoundException(long id) {
        super("Account with id " + id + " does not exist");
        this.id = id;
    }

    public long getId() {
        return id;
    }
}
