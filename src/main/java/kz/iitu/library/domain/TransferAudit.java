package kz.iitu.library.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Lab 9, task B: one row of the audit trail (V4__create_transfer_audit.sql). */
@Entity
@Table(name = "transfer_audit")
public class TransferAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String message;

    // the propagation the row was written with: REQUIRED, REQUIRES_NEW, ...
    @Column(nullable = false, length = 20)
    private String propagation;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected TransferAudit() { }

    public TransferAudit(String message, String propagation) {
        this.message = message;
        this.propagation = propagation;
    }

    public Long getId() { return id; }

    public String getMessage() { return message; }

    public String getPropagation() { return propagation; }

    public Instant getCreatedAt() { return createdAt; }
}
