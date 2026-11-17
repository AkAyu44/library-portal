package kz.iitu.library.token;

import java.util.List;
import java.util.Optional;

/** Lab 11: the outcome of validating one token. {@code jwt} is present only when the text parsed at all. */
public record ValidationReport(boolean accepted, List<Check> checks, Jwt jwt) {

    public Optional<Check> firstFailure() {
        return checks.stream().filter(Check::failed).findFirst();
    }
}
