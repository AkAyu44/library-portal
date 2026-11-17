package kz.iitu.library.token;

import java.util.List;

/** Lab 11: a person in the (synthetic) directory: who they are, their roles and the attributes ABAC will use. */
public record Person(String id, String name, List<String> roles, String department) { }
