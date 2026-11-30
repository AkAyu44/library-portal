package kz.iitu.library.tasks;

/** Lab 12: the "clear not-found result" of task 4; ApiExceptionHandler maps it to 404. */
public class TaskNotFoundException extends RuntimeException {

    private final long id;

    public TaskNotFoundException(long id) {
        super("Task " + id + " does not exist");
        this.id = id;
    }

    public long getId() {
        return id;
    }
}
