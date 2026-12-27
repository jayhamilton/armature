package com.addf.backend.armature.datasource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import tools.jackson.databind.json.JsonMapper;

/**
 * A saved question to a service (SPEC-INC-14, 14b), as a Jira dashboard's saved filter is: where to read, what to take
 * from the answer, and what it looks like. Gadgets name it by id, so everyone picks "Open tickets by status" and only
 * its maker sees JSON.
 *
 * <p>It belongs to an organization: only its members' gadgets can read it.
 *
 * @param id a UUID
 * @param organizationId whose it is
 * @param ownerId who made it
 * @param definition everything its maker chose
 * @param lastUpdate when it was made or last changed
 */
@AggregateRoot
public record Dataset(@Identity String id, String organizationId, String ownerId, Definition definition, Instant lastUpdate) {

    static final int MAX_NAME = 100;
    static final int MAX_DESCRIPTION = 300;
    static final int MAX_COLUMNS = 30;
    static final int MAX_POLL_SECONDS = 86_400;

    /** What the data looks like, in the words {@code @armature/elements} uses for what each gadget draws. */
    public enum Shape {
        /** Rows of {@code name} and {@code value}. */
        points,
        /** Named lines of points, as the service sends them. */
        series,
        /** Groups of {@code x}, {@code y}, and {@code r}, as the service sends them. */
        bubbles,
        /** Any rows. */
        rows,
        /** One value. */
        statistic
    }

    /**
     * One member of each row.
     *
     * @param name what it is called, and a table's column title
     * @param from a JSON Pointer into the service's row
     */
    public record Column(String name, String from) {
    }

    /**
     * Counting or adding up instead of showing rows.
     *
     * @param measure {@code count} or {@code sum}
     * @param of for {@code sum}, a JSON Pointer to the number in each row
     * @param by a JSON Pointer to what the rows are grouped by; {@code null} for one number over all of them
     */
    public record Summary(String measure, String of, String by) {
    }

    /**
     * What a person chooses.
     *
     * @param endpointId the endpoint, which an administrator connected
     * @param path added to the endpoint's address, starting with {@code /} or {@code ?}; may be empty
     * @param select a JSON Pointer to the part of the answer to use; empty for all of it
     * @param columns the members of each row, in order; empty to keep rows as they come
     * @param summarize counting or adding up, or {@code null}
     * @param pollSeconds how often an open board reads it again
     */
    public record Definition(String name, String description, String endpointId, String path, String select,
            List<Column> columns, Summary summarize, Shape shape, int pollSeconds) {

        public Definition {
            name = name == null ? "" : name.strip();
            description = description == null ? "" : description.strip();
            path = path == null ? "" : path.strip();
            select = select == null ? "" : select;
            // Not List.copyOf, which refuses the null that a request may hold and that validated() reports.
            columns = columns == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(columns));
        }

        /** This definition, when it keeps every rule a definition has on its own. */
        Definition validated() {
            List<FieldProblem> problems = new ArrayList<>();
            check(problems, !name.isEmpty() && name.length() <= MAX_NAME, "/name",
                    "a dataset needs a name of at most " + MAX_NAME + " characters.");
            check(problems, description.length() <= MAX_DESCRIPTION, "/description",
                    "a description has at most " + MAX_DESCRIPTION + " characters.");
            check(problems, pollSeconds >= DataSourceSpec.MIN_POLL_SECONDS && pollSeconds <= MAX_POLL_SECONDS,
                    "/pollSeconds", "between " + DataSourceSpec.MIN_POLL_SECONDS + " and " + MAX_POLL_SECONDS + " seconds.");
            checkReading(problems);
            check(problems, shape != null, "/shape", "a dataset says what its data looks like.");
            if (shape != null) {
                checkShape(problems);
            }
            if (!problems.isEmpty()) {
                throw new InvalidRequestException(problems);
            }
            return this;
        }

        /** The rules a preview needs too, before there is a name. */
        Definition readable() {
            List<FieldProblem> problems = new ArrayList<>();
            checkReading(problems);
            if (!problems.isEmpty()) {
                throw new InvalidRequestException(problems);
            }
            return this;
        }

        /** The data source this describes, as a gadget could have kept it. */
        DataSourceSpec source(JsonMapper json) {
            Map<String, Object> source = new LinkedHashMap<>();
            source.put("@type", "RestSource");
            source.put("endpoint", Map.of("id", endpointId));
            source.put("path", path);
            source.put("select", select);
            if (!columns.isEmpty()) {
                Map<String, String> map = new LinkedHashMap<>();
                columns.forEach(column -> map.put(column.name(), column.from()));
                source.put("map", map);
            }
            if (summarize != null) {
                source.put("summarize", summarize);
            }
            source.put("updateMode", UpdateMode.POLL.value());
            source.put("pollSeconds", pollSeconds);
            return new DataSourceSpec(json.valueToTree(source));
        }

        private void checkReading(List<FieldProblem> problems) {
            check(problems, endpointId != null && !endpointId.isBlank(), "/endpoint/id", "a dataset names its endpoint.");
            check(problems, EndpointClient.staysUnder(path), "/path", EndpointClient.PATH_RULE);
            check(problems, columns.size() <= MAX_COLUMNS, "/columns", "at most " + MAX_COLUMNS + " columns.");
            Set<String> names = new HashSet<>();
            for (int index = 0; index < columns.size(); index++) {
                Column column = columns.get(index);
                check(problems, column != null && column.name() != null && !column.name().isBlank()
                        && names.add(column.name()), "/columns/" + index + "/name", "each column has a name of its own.");
                check(problems, column != null && column.from() != null, "/columns/" + index + "/from",
                        "a column says where in the row it is, as a JSON Pointer.");
            }
            check(problems, summarize == null || columns.isEmpty(), "/summarize",
                    "a dataset either has columns or is summarized.");
            check(problems, summarize == null || "count".equals(summarize.measure())
                    || "sum".equals(summarize.measure()) && summarize.of() != null, "/summarize/measure",
                    "count, or sum with 'of' for which number.");
        }

        private void checkShape(List<FieldProblem> problems) {
            boolean grouped = summarize != null && summarize.by() != null;
            boolean fits = switch (shape) {
                case points -> grouped || summarize == null && (columns.isEmpty() || has("name") && has("value"));
                case rows -> grouped || summarize == null;
                case series, bubbles -> summarize == null && columns.isEmpty();
                case statistic -> !grouped && columns.isEmpty();
            };
            check(problems, fits, "/shape", "'" + shape + "' is not what these columns and this summary give.");
        }

        private boolean has(String column) {
            return columns.stream().anyMatch(candidate -> candidate != null && column.equals(candidate.name()));
        }

        private static void check(List<FieldProblem> problems, boolean kept, String pointer, String rule) {
            if (!kept) {
                problems.add(new FieldProblem(pointer, rule));
            }
        }
    }
}
