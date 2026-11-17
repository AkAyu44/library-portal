package kz.iitu.library.token;

/** Lab 11: one line of a validation or decision report. */
public record Check(String name, Status status, String detail) {

    public enum Status { PASS, FAIL, SKIPPED }

    public static Check pass(String name, String detail) {
        return new Check(name, Status.PASS, detail);
    }

    public static Check fail(String name, String detail) {
        return new Check(name, Status.FAIL, detail);
    }

    public static Check skipped(String name, String detail) {
        return new Check(name, Status.SKIPPED, detail);
    }

    public boolean failed() {
        return status == Status.FAIL;
    }
}
