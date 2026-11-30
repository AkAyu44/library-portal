package kz.iitu.library.tasks;

/**
 * Lab 12, additional challenge: a service-layer exception for a page, size or sort the list cannot serve.
 * It extends IllegalArgumentException, so ApiExceptionHandler already answers it with 400 (a client error).
 */
public class InvalidPageRequestException extends IllegalArgumentException {

    public InvalidPageRequestException(String message) {
        super(message);
    }
}
