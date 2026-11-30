package kz.iitu.library.reviews;

/** Lab 13: a review id that does not exist; ApiExceptionHandler answers 404. */
public class ReviewNotFoundException extends RuntimeException {

    private final long id;

    public ReviewNotFoundException(long id) {
        super("Review " + id + " does not exist");
        this.id = id;
    }

    public long getId() {
        return id;
    }
}
