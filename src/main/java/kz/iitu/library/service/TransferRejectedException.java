package kz.iitu.library.service;

/**
 * Lab 9, task A: a checked exception. By default Spring rolls a transaction back only for
 * RuntimeException and Error; a checked exception is treated as a "business outcome" and the
 * transaction COMMITS — unless the method says rollbackFor = TransferRejectedException.class.
 */
public class TransferRejectedException extends Exception {

    public TransferRejectedException(String message) {
        super(message);
    }
}
