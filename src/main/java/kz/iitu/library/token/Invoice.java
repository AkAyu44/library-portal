package kz.iitu.library.token;

/** Lab 11: the protected resource of tasks E and F — an invoice with the attributes ABAC looks at. */
public record Invoice(String id, String department, String classification, String customer, int amount) { }
