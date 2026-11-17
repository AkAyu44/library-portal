package kz.iitu.library.token;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/** Lab 11: four synthetic invoices; they line up with the four cases of task E. */
@Component
public class Invoices {

    private static final List<Invoice> ALL = List.of(
            new Invoice("INV-1001", "finance", "internal", "Faculty of Business", 1200),
            new Invoice("INV-1002", "sales", "internal", "Library shop", 340),
            new Invoice("INV-1003", "finance", "confidential", "Research grant", 98000),
            new Invoice("INV-1004", "finance", "public", "Open-day catering", 450));

    public List<Invoice> all() {
        return ALL;
    }

    public Optional<Invoice> find(String id) {
        return ALL.stream().filter(i -> i.id().equals(id)).findFirst();
    }
}
