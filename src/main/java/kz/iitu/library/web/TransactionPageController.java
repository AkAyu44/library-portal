package kz.iitu.library.web;

import kz.iitu.library.repository.TransferAuditRepository;
import kz.iitu.library.service.AccountService;
import kz.iitu.library.transaction.IsolationLab;
import kz.iitu.library.transaction.LabReport;
import kz.iitu.library.transaction.MigrationHistory;
import kz.iitu.library.transaction.OptimisticLockLab;
import kz.iitu.library.transaction.TransactionLab;
import kz.iitu.library.transaction.TransferMode;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

/**
 * Lab 9: the workbench — every experiment of the lab behind a form or a button, with the result
 * shown as a timeline instead of raw JSON. Post/Redirect/Get as in lab 6: each POST runs one
 * experiment, puts its LabReport into a flash attribute and redirects back to GET /transactions,
 * so a page refresh never repeats a transfer.
 */
@Controller
@RequestMapping("/transactions")
public class TransactionPageController {

    private static final String BACK = "redirect:/transactions";

    private final AccountService accounts;
    private final TransferAuditRepository audits;
    private final TransactionLab transactions;
    private final IsolationLab isolation;
    private final OptimisticLockLab optimisticLock;
    private final MigrationHistory migrations;

    public TransactionPageController(AccountService accounts, TransferAuditRepository audits,
                                     TransactionLab transactions, IsolationLab isolation,
                                     OptimisticLockLab optimisticLock, MigrationHistory migrations) {
        this.accounts = accounts;
        this.audits = audits;
        this.transactions = transactions;
        this.isolation = isolation;
        this.optimisticLock = optimisticLock;
        this.migrations = migrations;
    }

    @GetMapping
    public String workbench(Model model) {
        model.addAttribute("accounts", accounts.findAll());
        model.addAttribute("modes", TransferMode.values());
        model.addAttribute("audits", audits.findTop10ByOrderByIdDesc());
        model.addAttribute("migrations", migrations.applied());
        return "transactions/workbench";
    }

    @PostMapping("/transfer")
    public String transfer(@RequestParam Long from, @RequestParam Long to, @RequestParam BigDecimal amount,
                           @RequestParam TransferMode mode, RedirectAttributes redirect) {
        if (from.equals(to)) {
            return show(redirect, new LabReport("Task A · " + mode, "Choose two different accounts", List.of()));
        }
        return show(redirect, transactions.transfer(from, to, amount, mode));
    }

    @PostMapping("/propagation")
    public String propagation(@RequestParam Propagation inner, RedirectAttributes redirect) {
        return show(redirect, transactions.propagation(inner));
    }

    @PostMapping("/mandatory")
    public String mandatory(RedirectAttributes redirect) {
        return show(redirect, transactions.mandatoryWithoutTransaction());
    }

    @PostMapping("/isolation")
    public String isolation(@RequestParam Isolation level, RedirectAttributes redirect) {
        return show(redirect, isolation.run(level));
    }

    @PostMapping("/optimistic-lock")
    public String optimisticLock(RedirectAttributes redirect) {
        return show(redirect, optimisticLock.run());
    }

    /** Task D in a form: open the page in two tabs, rename in the first, then in the second. */
    @PostMapping("/accounts/{id}/rename")
    public String rename(@PathVariable Long id, @RequestParam String ownerName, @RequestParam long version,
                         RedirectAttributes redirect) {
        String experiment = "Task D · rename account " + id;
        if (ownerName.isBlank() || ownerName.length() > 120) {
            return show(redirect, new LabReport(experiment, "The name must be 1–120 characters", List.of()));
        }
        try {
            accounts.rename(id, ownerName.strip(), version);
            return show(redirect, new LabReport(experiment, "Saved: the form carried the current version " + version,
                    List.of("UPDATE accounts ... WHERE id = " + id + " AND version = " + version + " -> 1 row")));
        } catch (OptimisticLockingFailureException e) {
            return show(redirect, new LabReport(experiment,
                    "CONFLICT — the form was opened at version " + version + ", but the account has changed since; "
                            + "the page is reloaded with the current data, nothing was overwritten",
                    List.of("Expected version " + version + ", the database has " + accounts.find(id).getVersion())));
        }
    }

    @PostMapping("/reset")
    public String reset(RedirectAttributes redirect) {
        accounts.resetDemoBalances();
        return show(redirect, new LabReport("Reset", "Alice 1000.00 and Bob 500.00 again", List.of()));
    }

    private static String show(RedirectAttributes redirect, LabReport report) {
        redirect.addFlashAttribute("report", report);
        redirect.addFlashAttribute("tone", tone(report.verdict()));
        return BACK;
    }

    /** The colour of the verdict: green for the expected safe outcome, amber for a surprise worth reading. */
    private static String tone(String verdict) {
        String v = verdict.toUpperCase();
        if (v.contains("PARTIAL") || v.contains("CONFLICT") || v.contains("LOST UPDATE") || v.contains("CHOOSE")
                || v.contains("MUST BE")) {
            return "warn";
        }
        return "ok";
    }
}
