package com.addf.backend.armature.capability;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * A range of versions as {@code engines.armature} writes it, the npm way: {@code ^1.2.0} (same major),
 * {@code ~1.2.0} (same minor), {@code 1.2.3} (exactly), {@code >=1.2.0}, {@code >1.2.0}, {@code <2.0.0},
 * {@code <=1.4.0}, {@code 1.x} or {@code 1.2.x}, and {@code *}. Comparators separated by spaces must all
 * hold. The platform rejects a manifest whose range misses its contract version (plan, "Mapping from VS
 * Code": incompatible manifests are rejected, not half loaded).
 */
public final class SemverRange {

    private final String text;
    private final Predicate<SemanticVersion> test;

    private SemverRange(String text, Predicate<SemanticVersion> test) {
        this.text = text;
        this.test = test;
    }

    /** The range, or empty when it is not one this class reads. */
    public static Optional<SemverRange> parse(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        List<Predicate<SemanticVersion>> all = new ArrayList<>();
        for (String part : text.trim().split("\\s+")) {
            Optional<Predicate<SemanticVersion>> comparator = comparator(part);
            if (comparator.isEmpty()) {
                return Optional.empty();
            }
            all.add(comparator.get());
        }
        return Optional.of(new SemverRange(text.trim(), version -> all.stream().allMatch(each -> each.test(version))));
    }

    public boolean includes(SemanticVersion version) {
        return test.test(version);
    }

    @Override
    public String toString() {
        return text;
    }

    private static Optional<Predicate<SemanticVersion>> comparator(String part) {
        if (part.equals("*") || part.equals("x")) {
            return Optional.of(version -> true);
        }
        for (String operator : List.of(">=", "<=", ">", "<", "^", "~", "=")) {
            if (part.startsWith(operator)) {
                return SemanticVersion.parse(part.substring(operator.length())).map(bound -> operation(operator, bound));
            }
        }
        if (part.endsWith(".x")) {
            return wildcard(part.substring(0, part.length() - 2));
        }
        return SemanticVersion.parse(part).map(exact -> version -> version.compareTo(exact) == 0);
    }

    private static Predicate<SemanticVersion> operation(String operator, SemanticVersion bound) {
        return switch (operator) {
            case ">=" -> version -> version.compareTo(bound) >= 0;
            case "<=" -> version -> version.compareTo(bound) <= 0;
            case ">" -> version -> version.compareTo(bound) > 0;
            case "<" -> version -> version.compareTo(bound) < 0;
            case "^" -> version -> version.compareTo(bound) >= 0 && caretSame(version, bound);
            case "~" -> version -> version.compareTo(bound) >= 0 && version.major() == bound.major()
                    && version.minor() == bound.minor();
            default -> version -> version.compareTo(bound) == 0;
        };
    }

    /** {@code ^} keeps the left most non zero number: {@code ^1.2.3} up to 2, {@code ^0.2.3} up to 0.3. */
    private static boolean caretSame(SemanticVersion version, SemanticVersion bound) {
        if (bound.major() > 0) {
            return version.major() == bound.major();
        }
        if (bound.minor() > 0) {
            return version.major() == 0 && version.minor() == bound.minor();
        }
        return version.major() == 0 && version.minor() == 0 && version.patch() == bound.patch();
    }

    /** {@code 1.x} or {@code 1.2.x}. */
    private static Optional<Predicate<SemanticVersion>> wildcard(String prefix) {
        String[] numbers = prefix.split("\\.");
        try {
            if (numbers.length == 1) {
                int major = Integer.parseInt(numbers[0]);
                return Optional.of(version -> version.major() == major);
            }
            if (numbers.length == 2) {
                int major = Integer.parseInt(numbers[0]);
                int minor = Integer.parseInt(numbers[1]);
                return Optional.of(version -> version.major() == major && version.minor() == minor);
            }
        } catch (NumberFormatException notNumbers) {
            return Optional.empty();
        }
        return Optional.empty();
    }
}
