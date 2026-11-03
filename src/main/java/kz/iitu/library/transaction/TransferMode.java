package kz.iitu.library.transaction;

/** Lab 9, task A: the four test cases of section 7, one per service method. */
public enum TransferMode {
    NORMAL("Plain @Transactional transfer"),
    FAIL_AFTER_DEBIT("RuntimeException after the debit, before the credit"),
    CHECKED_EXCEPTION("Checked exception after the debit, default rollback rules"),
    CHECKED_WITH_ROLLBACK_FOR("Checked exception after the debit, rollbackFor = TransferRejectedException");

    private final String description;

    TransferMode(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
