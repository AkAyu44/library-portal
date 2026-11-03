package kz.iitu.library.transaction;

import java.util.List;

/**
 * Lab 9: the result of one experiment, shared by the JSON endpoints (/api/lab9/*) and the
 * workbench page (/transactions). steps is the timeline in the order things happened;
 * verdict is the one-line observation that goes into the report.
 */
public record LabReport(String experiment, String verdict, List<String> steps) { }
