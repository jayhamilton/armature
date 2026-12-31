# 43. Charts state their finding from the numbers

## Status

Accepted (SPEC-INC-21, 21a, asked for by the owner on 2026-12-31).

## Context and Problem Statement

The owner wants boards to read like a report, in the way of a newspaper's graphics desk: a chart says what it shows in a
sentence and points the eye at it. Who writes that sentence?

## Considered Options

1. The assistant's model writes a sentence for each chart.
2. The chart works the sentence out from its own numbers, with fixed wording.
3. No sentence; only color the leader.

## Decision Outcome

Chosen option 2, with the leader colored as well.

- **There with no model,** at once, offline, and in the shared elements, so every host and every place a gadget is drawn
  says the same.
- **Never more than the numbers show:** a bar chart names its leader and its share of the total, with words only where
  they are true; a single line names its high point and compares it with the median only when it is at least twice as
  high. Nothing is said about causes.
- **A person can turn it off** (Say what the chart shows), for charts whose bars all matter alike.

### Consequences

- Findings are short and plain; a richer explanation stays the assistant's, asked for in words.
- Wording is English, as the rest of the gadgets' words are today.
