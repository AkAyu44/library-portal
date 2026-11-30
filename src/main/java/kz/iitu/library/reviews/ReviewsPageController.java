package kz.iitu.library.reviews;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Lab 13: the workbench next to the direct links — cache, async, scheduler behind buttons. */
@Controller
public class ReviewsPageController {

    @GetMapping("/reviews")
    public String workbench() {
        return "reviews/workbench";
    }
}
