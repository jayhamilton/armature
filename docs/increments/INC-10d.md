# INC-10d: Model provider fallback

Spec: [`.work/specs/SPEC-INC-10.md`](../../.work/specs/SPEC-INC-10.md), the INC-10d section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/10d-model-fallback`, from main after 10b.

## 1. Goal and vision link

The last part of production shape: a model provider that fails does not take the assistant down, and falling back is
counted, so it never quietly becomes the normal way, perhaps to a paid provider. This is MODEL_INTEGRATION's Phase 3,
partial since INC-01. Serves **the argument**: the assistant is the front door of the consolidated platform, so it has
to stay open.

## 2. What was built

| Piece | What it does |
| --- | --- |
| Module `model` | `ModelProvider` (the port), `FallbackChatModel` (Chain of Responsibility), `MeteredModelProvider` (Decorator), `ModelMetrics`, `ModelChainHealthIndicator`, `ModelProvidersConfiguration` |
| The chain | Replaces the chat model Spring AI configures; tries `armature.model.chain` in order. A call falls back on failure or on `armature.model.timeout` (60 s) while another provider can be tried; a stream falls back only before its first token |
| Providers | `ollama` and `anthropic`: the one Spring AI configures heads the chain unchanged, and the other is built by hand from the same `spring.ai.*` properties. `anthropic` joins only when named and its key is set |
| Metrics | `armature.model.requests` (provider, outcome), `armature.model.duration`, `armature.model.fallbacks` (from, to) |
| Health | `modelChain` is `DEGRADED` (still 200, sorted before `UP`) when over 10% of the last 100 turns fell back |
| Docs | [`docs/agent/model-fallback.md`](../agent/model-fallback.md) (how it works, the metrics, how to alarm), MODEL_INTEGRATION Phase 3 status, the Chain of Responsibility and Decorator pattern pages |

## 3. Diagrams changed

The module view gains `model`, which depends only on `patterns`; nothing depends on it, since the assistant still asks
Spring AI for a chat model and gets the chain.

## 4. Decisions

- **The configured provider heads the chain unchanged** (amends the spec's item 1): building every provider by hand
  would have changed how Steve's local Ollama starts (its model pull, its retries). Only the other providers are built
  by hand. By default the chain is that one provider, with its own options and no timeout, so a local run is exactly
  as before.
- **The timeout applies only when another provider can be tried:** the last provider takes as long as it needs, as
  the single provider always did.
- **Metrics stay unexposed** (amends the spec's item 3): 10c checks that the management endpoints show only health
  and info; a deployment exposes metrics behind its own network. The health status is public and says `DEGRADED`.
- **No OpenAI compatible provider:** no gateway exists to point at, and it needs `spring-ai-openai`; the port is ready.
- **No fallback in the middle of a stream** (spec decision 7).

## 5. Evidence

`FallbackChatModelTest`, with fake providers only: a failing provider passes the turn on and the fallback is counted
(requests by outcome and the fallback counter); a provider that answers means the next is never asked; a provider
slower than the timeout passes on, while the last provider takes as long as it needs; when all fail, the last failure
reaches the caller; a stream falls back before its first token but a failure after it is not finished by another
model; one provider keeps its own options while several share neutral ones; the health turns `DEGRADED` at a 50%
fallback rate. `ModelChainConfigurationTest`: by default the chain is `[ollama]`; naming `anthropic` without a key
leaves it out; with a key it follows the local model. Building a provider calls nothing.

## 6. Not done and why

- **Not tried against a real model.** Steve's rule of Dec 21 (no tasks that need Ollama tests) and the increment's
  rule against paid providers: every test uses fakes. The first live check is stopping a real Ollama mid session with
  `ARMATURE_MODEL_CHAIN=ollama,anthropic`, which calls a paid provider and so is Steve's call.
- **The hand built Anthropic provider is wired but has never answered a prompt** here, for the same reason.
- **No OpenAI compatible provider, no `demo` and `prod` profiles.**
- **The rate is per process** (in memory); several backends each report their own.

## 7. Next part's entry criteria

10d merged on green checks. 10e builds the side by side demo on top of the production shape.
