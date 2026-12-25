package com.addf.backend.armature.capability;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * A {@code when} clause: decides whether a contributed menu item is visible in a context (plan, "Where
 * {@code when} clauses and links meet"). The language is the part of VS Code's that a gadget menu needs
 * (SPEC-INC-06, decision 4): {@code ==}, {@code !=}, {@code &&}, {@code ||}, {@code !}, parentheses, context
 * keys such as {@code gadget.type} or {@code data.value}, and literals. On the right of a comparison a bare
 * word is a string, as in VS Code: {@code gadget.type == ConnectionHealthGadget}. A key on its own is true
 * when it has a value that is not {@code false}, {@code 0}, or empty.
 *
 * <h2>Pattern</h2>
 * Interpreter: {@link #parse} turns the text into a tree of {@link Expression} nodes, and each node knows how
 * to evaluate itself against a context. The grammar is the class hierarchy.
 *
 * <h2>Principle</h2>
 * Open/Closed: a new operator is a new node and a line in the parser; no evaluator elsewhere changes.
 *
 * <h2>Why here</h2>
 * Clauses come from manifests other teams write. Parsing at registration refuses a broken clause there,
 * rather than leaving a menu item that never shows; evaluating on the server keeps visibility and
 * permission in one place (decision 13).
 *
 * <h2>How to extend</h2>
 * Add a record to {@link Expression}'s {@code permits}, implement {@code evaluate}, and teach the parser its
 * syntax. {@code WhenClauseTest} lists what each operator does.
 *
 * <h2>See also</h2>
 * {@code docs/extension/contribution-points.md}, {@code docs/patterns/interpreter-specification.md}.
 */
@DesignPattern(pattern = Pattern.INTERPRETER_SPECIFICATION, role = "Client", doc = "docs/patterns/interpreter-specification.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "A new operator is a new expression node.")
public final class WhenClause {

    private final String text;
    private final Expression expression;

    private WhenClause(String text, Expression expression) {
        this.text = text;
        this.expression = expression;
    }

    /**
     * Reads a clause.
     *
     * @throws InvalidClauseException saying what is wrong and where
     */
    public static WhenClause parse(String text) {
        Parser parser = new Parser(text == null ? "" : text);
        Expression expression = parser.expression();
        parser.expectEnd();
        return new WhenClause(text, expression);
    }

    /** Whether the clause holds; a key the context does not have has no value. */
    public boolean holds(Map<String, ?> context) {
        return expression.evaluate(context);
    }

    @Override
    public String toString() {
        return text;
    }

    /** A clause that cannot be read, with the reason; becomes a field problem on the manifest. */
    public static class InvalidClauseException extends RuntimeException {
        public InvalidClauseException(String message) {
            super(message);
        }
    }

    /** A node of the clause's tree: the Interpreter's AbstractExpression. */
    sealed interface Expression permits Key, Comparison, Not, And, Or {
        boolean evaluate(Map<String, ?> context);
    }

    /** A context key on its own: true when it has a value that is not false, zero, or empty. */
    record Key(String name) implements Expression {
        @Override
        public boolean evaluate(Map<String, ?> context) {
            Object value = context.get(name);
            return value != null && !value.equals(Boolean.FALSE) && !String.valueOf(value).isEmpty()
                    && !isZero(value);
        }

        private static boolean isZero(Object value) {
            return value instanceof Number number && new BigDecimal(number.toString()).signum() == 0;
        }
    }

    /** {@code key == literal} or {@code key != literal}; numbers compare as numbers, anything else as text. */
    record Comparison(String key, String literal, boolean equal) implements Expression {
        @Override
        public boolean evaluate(Map<String, ?> context) {
            Object value = context.get(key);
            boolean same = value != null && same(value.toString(), literal);
            return equal == same;
        }

        private static boolean same(String value, String literal) {
            try {
                return new BigDecimal(value).compareTo(new BigDecimal(literal)) == 0;
            } catch (NumberFormatException notNumbers) {
                return Objects.equals(value, literal);
            }
        }
    }

    record Not(Expression operand) implements Expression {
        @Override
        public boolean evaluate(Map<String, ?> context) {
            return !operand.evaluate(context);
        }
    }

    record And(Expression left, Expression right) implements Expression {
        @Override
        public boolean evaluate(Map<String, ?> context) {
            return left.evaluate(context) && right.evaluate(context);
        }
    }

    record Or(Expression left, Expression right) implements Expression {
        @Override
        public boolean evaluate(Map<String, ?> context) {
            return left.evaluate(context) || right.evaluate(context);
        }
    }

    /**
     * Recursive descent over the grammar
     * {@code or := and ('||' and)*; and := unary ('&&' unary)*; unary := '!' unary | '(' or ')' | key (('=='|'!=') literal)?}.
     */
    private static final class Parser {

        private final List<String> tokens;
        private int next;

        Parser(String text) {
            this.tokens = tokenize(text);
        }

        Expression expression() {
            if (tokens.isEmpty()) {
                throw new InvalidClauseException("the clause is empty.");
            }
            Expression left = and();
            while (accept("||")) {
                left = new Or(left, and());
            }
            return left;
        }

        void expectEnd() {
            if (next < tokens.size()) {
                throw new InvalidClauseException("unexpected '" + tokens.get(next) + "'.");
            }
        }

        private Expression and() {
            Expression left = unary();
            while (accept("&&")) {
                left = new And(left, unary());
            }
            return left;
        }

        private Expression unary() {
            if (accept("!")) {
                return new Not(unary());
            }
            if (accept("(")) {
                Expression inner = expression();
                if (!accept(")")) {
                    throw new InvalidClauseException("a '(' is not closed.");
                }
                return inner;
            }
            String key = take("a context key");
            if (!isKey(key)) {
                throw new InvalidClauseException("'" + key + "' is not a context key such as gadget.type.");
            }
            if (accept("==")) {
                return new Comparison(key, literal(), true);
            }
            if (accept("!=")) {
                return new Comparison(key, literal(), false);
            }
            return new Key(key);
        }

        private String literal() {
            String token = take("a value");
            if (token.startsWith("'") || token.startsWith("\"")) {
                return token.substring(1, token.length() - 1);
            }
            if (List.of("&&", "||", "!", "(", ")", "==", "!=").contains(token)) {
                throw new InvalidClauseException("a value is missing before '" + token + "'.");
            }
            return token;
        }

        private boolean accept(String token) {
            if (next < tokens.size() && tokens.get(next).equals(token)) {
                next++;
                return true;
            }
            return false;
        }

        private String take(String what) {
            if (next >= tokens.size()) {
                throw new InvalidClauseException(what + " is missing at the end.");
            }
            return tokens.get(next++);
        }

        private static boolean isKey(String token) {
            return token.matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)*");
        }

        private static List<String> tokenize(String text) {
            List<String> tokens = new ArrayList<>();
            int i = 0;
            while (i < text.length()) {
                char c = text.charAt(i);
                if (Character.isWhitespace(c)) {
                    i++;
                } else if (text.startsWith("&&", i) || text.startsWith("||", i) || text.startsWith("==", i)
                        || text.startsWith("!=", i)) {
                    tokens.add(text.substring(i, i + 2));
                    i += 2;
                } else if (c == '!' || c == '(' || c == ')') {
                    tokens.add(String.valueOf(c));
                    i++;
                } else if (c == '\'' || c == '"') {
                    int end = text.indexOf(c, i + 1);
                    if (end < 0) {
                        throw new InvalidClauseException("a quoted value is not closed.");
                    }
                    tokens.add(text.substring(i, end + 1));
                    i = end + 1;
                } else {
                    int start = i;
                    while (i < text.length() && !Character.isWhitespace(text.charAt(i)) && "!()&|='\"".indexOf(text.charAt(i)) < 0) {
                        i++;
                    }
                    if (start == i) {
                        throw new InvalidClauseException("'" + c + "' is not understood here.");
                    }
                    tokens.add(text.substring(start, i));
                }
            }
            return tokens;
        }
    }
}
