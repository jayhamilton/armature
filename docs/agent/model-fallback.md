# Model provider fallback

The assistant keeps answering when its model provider fails (SPEC-INC-10, 10d; MODEL_INTEGRATION Phase 3), and an
operator can see when that happens, so falling back never quietly becomes the normal way.

## How it works

Spring AI 2.0 configures exactly one chat model, chosen by `spring.ai.model.chat` (`AGENT_CHAT_MODEL`). Armature puts
a `FallbackChatModel` in its place: a Chain of Responsibility over the providers named in `armature.model.chain`
(`ARMATURE_MODEL_CHAIN`), in order.

- **A call** (an A2A request in words) goes to the first provider. If it fails, or takes longer than
  `armature.model.timeout` (60 s) while there is another provider to try, the next one is asked. The last provider
  takes as long as it needs.
- **A stream** (the chat panel) falls back only before its first token: if the provider fails or sends nothing within
  the timeout, the next one answers from the start. After the first token, a failure goes to the person as an error,
  since finishing half an answer with another model would read as one answer that changed its mind.
- **One provider, as before:** by default the chain is just the configured provider, with its own options, no timeout,
  and no fallback. With several, each answers with its own model and settings.

| Provider id | Comes from | Joins the chain |
| --- | --- | --- |
| `ollama` | Spring AI's configuration, or built from `spring.ai.ollama.*` when another provider is the configured one | Whenever named |
| `anthropic` | Spring AI's configuration, or built from `spring.ai.anthropic.*` | Only when named **and** `ANTHROPIC_API_KEY` is set; it is a paid provider |

A provider named but not configured is left out, with a warning in the log.

**Example:** keep the local model first and fall back to Anthropic:

```bash
AGENT_CHAT_MODEL=ollama ARMATURE_MODEL_CHAIN=ollama,anthropic ANTHROPIC_API_KEY=... ./mvnw spring-boot:run
```

## Seeing the fallback

`MeteredModelProvider`, a Decorator on each provider, counts every request:

| Metric | Tags | What it says |
| --- | --- | --- |
| `armature.model.requests` | `provider`, `outcome` (`succeeded`, `failed`, `cancelled`) | Each provider's requests and how they ended |
| `armature.model.duration` | `provider` | How long each provider took |
| `armature.model.fallbacks` | `from`, `to` | Each turn passed from one provider to the next |

**The health indicator `modelChain`** in `/actuator/health` turns `DEGRADED` when more than 10% of the last 100 turns
fell back. `DEGRADED` still answers 200, since the assistant works, but it sorts before `UP`, so the overall status
says it. Its details (the chain, the recent turns, the rate) show only where an operator turns health details on.

## Alarming on it

The metrics stay inside the application unless a deployment exposes them: `/actuator/metrics` is not open to the
internet (the penetration test checks the management endpoints). A deployment adds `metrics`, or a registry such as
Prometheus, to `management.endpoints.web.exposure.include` behind its own network, and alarms on:

- the health status `DEGRADED`, the simplest signal; or
- `rate(armature.model.fallbacks[15m]) / rate(armature.model.requests{provider="<first>"}[15m]) > 0.1`, the same rule
  over a window of its choosing; and
- any `armature.model.requests{provider="anthropic"}` at all, where the paid provider is meant only for emergencies.

## Not yet

- **No OpenAI provider,** for OpenAI's own models (the ones Codex uses) or an OpenAI compatible gateway: the port is
  ready for it, but it needs `spring-ai-openai` and a key or a gateway to point at.
- **No Copilot provider:** it would need the Copilot SDK, which runs a whole agent rather than a model.
  [Use Copilot and Codex](../developer/extend/copilot-and-codex.md) compares the options.
- **Tested with fake providers only.** No real model ran in the build (Steve's rule of Dec 21 on Ollama tests, and no
  paid provider is called); stopping a real Ollama mid session is the first live check.
