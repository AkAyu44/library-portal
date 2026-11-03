package kz.iitu.library.repository;

import kz.iitu.library.domain.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Lab 9: the repository of section 6. */
public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findAllByOrderByIdAsc();

    Optional<Account> findByOwnerName(String ownerName);

    /**
     * Task C: a scalar query always goes to the database. findById would answer the second read
     * from the persistence context (first-level cache), and the isolation level would not be visible.
     */
    @Query("select a.balance from Account a where a.id = :id")
    BigDecimal balanceOf(@Param("id") Long id);

    /** Task C: a write of the row in the current transaction, without loading the entity. */
    @Transactional      // query methods inherit readOnly = true from SimpleJpaRepository; an UPDATE needs a writable one
    @Modifying
    @Query("update Account a set a.balance = a.balance + :delta where a.id = :id")
    int addToBalance(@Param("id") Long id, @Param("delta") BigDecimal delta);
}
