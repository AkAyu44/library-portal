package kz.iitu.library.service;

/** Lab 9: the unchecked exception thrown on purpose in the middle of a transaction (tasks A and B). */
public class SimulatedFailureException extends RuntimeException {

    public SimulatedFailureException(String message) {
        super(message);
    }
}
