package kz.iitu.library.tasks;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Lab 12, task 6: derived queries are the "custom queries" the @DataJpaTest slice exercises. */
public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByCompleted(boolean completed);

    List<Task> findByTitleContainingIgnoreCase(String fragment);

    /** Additional challenge: the filtered, paged and sorted list. */
    Page<Task> findByCompleted(boolean completed, Pageable pageable);
}
