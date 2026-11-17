package kz.iitu.library.token;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Lab 11, task E: attribute-based access control. The rule is a formula over attributes of the subject,
 * the resource and the environment; no role is mentioned. All conditions must be true (AND).
 * The extension is the extra attribute of task E, «environment.time_window»: the rule is then policy v2.
 */
@Component
public class Abac {

    public static final int OPENING_HOUR = 8;
    public static final int CLOSING_HOUR = 20;

    /** @param hour hour of the request 0–23, or {@code null} when the time window is not part of the policy */
    public record Input(String subjectDepartment, String resourceDepartment, String classification,
                        boolean deviceManaged, Integer hour) { }

    public record Outcome(boolean allowed, List<Check> conditions, String policyVersion) {
        public String reason() {
            return allowed ? "all conditions are true"
                    : conditions.stream().filter(Check::failed).map(Check::name).reduce((a, b) -> a + ", " + b).orElse("") + " false";
        }
    }

    public Outcome evaluate(Input in) {
        List<Check> conditions = new ArrayList<>();
        boolean sameDepartment = in.subjectDepartment() != null && in.subjectDepartment().equals(in.resourceDepartment());
        conditions.add(sameDepartment
                ? Check.pass("subject.department = resource.department", in.subjectDepartment() + " = " + in.resourceDepartment())
                : Check.fail("subject.department = resource.department", in.subjectDepartment() + " ≠ " + in.resourceDepartment()));
        boolean classified = "internal".equals(in.classification()) || "public".equals(in.classification());
        conditions.add(classified
                ? Check.pass("resource.classification ∈ {internal, public}", "classification = " + in.classification())
                : Check.fail("resource.classification ∈ {internal, public}", "classification = " + in.classification()));
        conditions.add(in.deviceManaged()
                ? Check.pass("environment.device_managed = true", "managed device")
                : Check.fail("environment.device_managed = true", "unmanaged device"));
        String version = TokenSettings.POLICY_VERSION;
        if (in.hour() != null) {
            version = "invoice-policy-v2";
            boolean inside = in.hour() >= OPENING_HOUR && in.hour() < CLOSING_HOUR;
            conditions.add(inside
                    ? Check.pass("environment.time_window " + OPENING_HOUR + ":00–" + CLOSING_HOUR + ":00", "hour = " + in.hour())
                    : Check.fail("environment.time_window " + OPENING_HOUR + ":00–" + CLOSING_HOUR + ":00", "hour = " + in.hour()));
        }
        return new Outcome(conditions.stream().noneMatch(Check::failed), conditions, version);
    }
}
