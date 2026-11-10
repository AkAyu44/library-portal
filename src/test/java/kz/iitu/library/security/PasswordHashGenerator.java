package kz.iitu.library.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Lab 10, task 2.2: prints the BCrypt hashes that V6__security.sql stores. Not a test — a tool.
 * Run it twice: the same password gives a different hash every time, because each call draws a
 * new random 16-byte salt and writes it into the hash itself ($2a$10$ + 22 chars of salt + 31 of hash).
 */
public final class PasswordHashGenerator {

    private PasswordHashGenerator() { }

    public static void main(String[] args) {
        var encoder = new BCryptPasswordEncoder();
        String[] passwords = args.length > 0 ? args : new String[]{"user123", "admin123"};
        for (String password : passwords) {
            String hash = encoder.encode(password);
            System.out.printf("%-9s %s  (length %d, matches: %b)%n",
                    password, hash, hash.length(), encoder.matches(password, hash));
        }
    }
}
