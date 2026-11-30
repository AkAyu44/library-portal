package kz.iitu.library.tasks;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Lab 12: the convenient interface next to the direct /api/tasks links — a page that runs the API from a form. */
@Controller
public class TasksPageController {

    @GetMapping("/tasks")
    public String workbench() {
        return "tasks/workbench";
    }
}
