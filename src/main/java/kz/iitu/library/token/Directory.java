package kz.iitu.library.token;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lab 11: the people of the handout (Alex, Sam, Riley) plus Sally from sales for the ABAC case 2.
 * The three accounts of lab 10 are mapped onto them, so the OAuth flow signs in with the same
 * login form as the rest of the site: user → Alex, reader → Sam, admin → Riley.
 */
@Component
public class Directory {

    private static final List<Person> PEOPLE = List.of(
            new Person("alex", "Alex", List.of("viewer"), "finance"),
            new Person("sam", "Sam", List.of("finance-analyst"), "finance"),
            new Person("riley", "Riley", List.of("billing-admin"), "finance"),
            new Person("sally", "Sally", List.of("viewer"), "sales"));

    private static final Map<String, String> LOGINS = Map.of("user", "alex", "reader", "sam", "admin", "riley");

    public List<Person> all() {
        return PEOPLE;
    }

    public Optional<Person> byId(String id) {
        return PEOPLE.stream().filter(p -> p.id().equals(id)).findFirst();
    }

    public Person forLogin(String username) {
        return byId(LOGINS.getOrDefault(username, "alex")).orElseThrow();
    }
}
