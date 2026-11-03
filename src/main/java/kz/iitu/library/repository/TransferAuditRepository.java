package kz.iitu.library.repository;

import kz.iitu.library.domain.TransferAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Lab 9, task B. */
public interface TransferAuditRepository extends JpaRepository<TransferAudit, Long> {

    List<TransferAudit> findTop10ByOrderByIdDesc();

    long countByMessage(String message);
}
