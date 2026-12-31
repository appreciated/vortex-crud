package com.github.appreciated.vortex_forge.performance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Collects the results as Markdown, with everything that looks wrong at the top. The times at all database sizes are next to each other.
 */
class Report {

    private static final int REPEATED_STATEMENTS = 10;
    private static final double SLOW_STATEMENT_MILLIS = 50;
    private static final long KEPT_KILOBYTES = 100;
    /** The largest database is usually five times as large as the smallest one. */
    private static final double GROWTH = 2;
    private static final double GROWTH_MILLIS = 50;

    private record Case(double millis, List<Traces.Statement> statements) {
    }

    private static class Finding {
        private final Set<String> names = new LinkedHashSet<>();
        private double highest;
    }

    private final Map<String, Finding> findings = new LinkedHashMap<>();
    /** By section, name and database size. */
    private final Map<String, Map<String, Map<String, Case>>> cases = new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> rowsBySize = new LinkedHashMap<>();
    private final Set<String> failed = new HashSet<>();
    private final StringBuilder details = new StringBuilder();
    private String size;
    private String section;

    void size(String size, Map<String, Integer> rows) {
        this.size = size;
        rowsBySize.put(size, rows);
    }

    void cases(String title) {
        section = title;
    }

    void section(String title, String... columns) {
        details.append(header(title, List.of(columns)));
    }

    void row(Object... values) {
        details.append(line(List.of(values)));
    }

    void measured(String name, double millis, List<Traces.Statement> statements) {
        cases.computeIfAbsent(section, key -> new LinkedHashMap<>()).computeIfAbsent(name, key -> new LinkedHashMap<>())
                .put(size, new Case(millis, statements));
        System.out.printf(Locale.ROOT, "%s, %s: %.0f ms%n", size, name, millis);
        Map.Entry<String, Long> mostRepeated = mostRepeated(statements);
        if (mostRepeated.getValue() >= REPEATED_STATEMENTS) {
            finding(name, "repeats " + shortened(mostRepeated.getKey()) + ", up to %.0f times", mostRepeated.getValue());
        }
        statements.stream().max(Comparator.comparingDouble(Traces.Statement::millis))
                .filter(slowest -> slowest.millis() >= SLOW_STATEMENT_MILLIS)
                .ifPresent(slowest -> finding(name, "waits up to %.0f ms for " + shortened(slowest.sql()), slowest.millis()));
    }

    void memory(String page, long kilobytes) {
        row(page, kilobytes);
        System.out.println(size + ", " + page + ": " + kilobytes + " KB kept per visit");
        if (kilobytes >= KEPT_KILOBYTES) {
            finding(page, "keeps " + kilobytes + " KB per visit after the user left it");
        }
    }

    /** It isn't measured again with more data. */
    void failed(String name, String problem) {
        failed.add(name);
        System.out.println(size + ", " + name + ": " + problem);
        finding(name, "with " + size + ": " + problem);
    }

    boolean hasFailed(String name) {
        return failed.contains(name);
    }

    void finding(String name, String problem) {
        finding(name, problem.replace("%", "%%"), 0);
    }

    private void finding(String name, String problem, double value) {
        Finding finding = findings.computeIfAbsent(problem, key -> new Finding());
        finding.names.add(name);
        finding.highest = Math.max(finding.highest, value);
    }

    void write(String example, String introduction, Path file) throws IOException {
        List<String> problems = new ArrayList<>(growth());
        findings.forEach((problem, finding) -> problems.add("- **" + String.join("**, **", finding.names) + "**: "
                + String.format(Locale.ROOT, problem, finding.highest)));
        String listed = problems.isEmpty() ? "None" : String.join("\n", problems);
        String text = "# " + example + "\n\n" + introduction + "\n\n## Findings\n\n" + listed + "\n" + measurements() + details + rows();
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
        System.out.println("\n" + example + " with " + size + ": " + problems.size() + " findings\n" + listed + "\nReport: " + file.toUri());
    }

    private List<String> growth() {
        List<String> growing = new ArrayList<>();
        cases.values().forEach(section -> section.forEach((name, bySize) -> {
            List<Double> millis = bySize.values().stream().map(Case::millis).toList();
            double smallest = millis.getFirst();
            double largest = millis.getLast();
            if (largest > smallest * GROWTH && largest - smallest > GROWTH_MILLIS) {
                growing.add("- **" + name + "**: gets slower with more data: "
                        + bySize.entrySet().stream().map(entry -> "%.0f ms with %s".formatted(entry.getValue().millis(), entry.getKey()))
                        .collect(Collectors.joining(", ")));
            }
        }));
        return growing;
    }

    private String measurements() {
        StringBuilder text = new StringBuilder();
        cases.forEach((title, section) -> {
            List<String> columns = new ArrayList<>(List.of("Case"));
            rowsBySize.keySet().forEach(size -> columns.add("ms with " + size));
            columns.addAll(List.of("SQL", "ms in SQL", "Same statement"));
            text.append(header(title, columns));
            section.forEach((name, bySize) -> {
                List<Object> values = new ArrayList<>(List.of(name));
                rowsBySize.keySet().forEach(size -> values.add(bySize.containsKey(size) ? decimal(bySize.get(size).millis()) : "failed"));
                List<Traces.Statement> statements = List.copyOf(bySize.values()).getLast().statements();
                values.add(statements.size());
                values.add(decimal(statements.stream().mapToDouble(Traces.Statement::millis).sum()));
                values.add(mostRepeated(statements).getValue());
                text.append(line(values));
            });
        });
        return text.toString();
    }

    private String rows() {
        List<String> columns = new ArrayList<>(List.of("Table"));
        columns.addAll(rowsBySize.keySet());
        StringBuilder text = new StringBuilder(header("Rows", columns));
        rowsBySize.values().iterator().next().keySet().forEach(table -> {
            List<Object> values = new ArrayList<>(List.of(table));
            rowsBySize.values().forEach(rows -> values.add(rows.get(table)));
            text.append(line(values));
        });
        return text.toString();
    }

    /** Within one HTTP request, because each request checks the signed-in user again. */
    private static Map.Entry<String, Long> mostRepeated(List<Traces.Statement> statements) {
        return statements.stream().collect(Collectors.groupingBy(statement -> List.of(statement.sql(), statement.request()), Collectors.counting()))
                .entrySet().stream().max(Map.Entry.comparingByValue())
                .map(repeated -> Map.entry(repeated.getKey().getFirst(), repeated.getValue())).orElse(Map.entry("", 0L));
    }

    private static String header(String title, List<String> columns) {
        return "\n## " + title + "\n\n" + line(columns) + "|" + "---|".repeat(columns.size()) + "\n";
    }

    private static String line(List<?> values) {
        return "| " + values.stream().map(String::valueOf).collect(Collectors.joining(" | ")) + " |\n";
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String shortened(String sql) {
        String line = sql.replaceAll("\\s+", " ").replace("|", "\\|");
        return "`" + (line.length() <= 200 ? line : line.substring(0, 90) + " … " + line.substring(line.length() - 100)).replace("`", "").replace("%", "%%") + "`";
    }
}
