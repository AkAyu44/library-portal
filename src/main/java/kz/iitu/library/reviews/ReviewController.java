package kz.iitu.library.reviews;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lab 13, variant 7: the review API. GET /api/reviews?bookId= is the cached read; every write evicts.
 * POST /api/reviews/{id}/moderate shows task 2: mode=async answers at once, mode=self is the self-invocation
 * mistake and answers after the full delay.
 */
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService service;
    private final ModerationService moderation;

    public ReviewController(ReviewService service, ModerationService moderation) {
        this.service = service;
        this.moderation = moderation;
    }

    @GetMapping
    public BookReviews forBook(@RequestParam long bookId) {
        return service.forBook(bookId);
    }

    /** 201 at once: the moderation runs on an async- thread and the review is PENDING until it finishes. */
    @PostMapping
    public ResponseEntity<ReviewDto> add(@Valid @RequestBody ReviewRequest request) {
        ReviewDto created = service.add(request);
        return ResponseEntity.created(URI.create("/api/reviews/" + created.id())).body(created);
    }

    public record EditRequest(@NotBlank(message = "must not be blank") String text,
                              @Min(value = 1, message = "from 1 to 5") @Max(value = 5, message = "from 1 to 5") int rating) { }

    @PutMapping("/{id}")
    public ReviewDto edit(@PathVariable long id, @Valid @RequestBody EditRequest request) {
        return service.edit(id, request.text(), request.rating());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/moderate")
    public ResponseEntity<Map<String, Object>> moderate(@PathVariable long id,
                                                        @RequestParam(defaultValue = "async") String mode) {
        service.find(id);                                       // 404 for an unknown id before anything starts
        String requestThread = Thread.currentThread().getName();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("mode", mode);
        body.put("requestThread", requestThread);
        if ("self".equals(mode)) {
            ModerationResult result = moderation.checkViaSelfInvocation(id);
            body.put("ranOn", result.thread());
            body.put("tookMillis", result.tookMillis());
            body.put("note", "self-invocation: no proxy, so no @Async — the request waited for the whole check");
            return ResponseEntity.ok(body);
        }
        if (!"async".equals(mode)) {
            throw new IllegalArgumentException("mode must be async or self, got '" + mode + "'");
        }
        moderation.check(id);                                    // not awaited: the response does not depend on it
        body.put("note", "accepted: the check runs on an async- thread, see the log; the review stays PENDING until it ends");
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(body);
    }
}
