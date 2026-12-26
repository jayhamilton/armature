# web/packages

Framework free packages shared by every UI host, per
[`docs/plan/armature-plan.md`](../../docs/plan/armature-plan.md#multi-framework-ui).

- **[`core`](core/README.md)** (started in INC-00c with the `@type` Strategy registry; the AG-UI
  stream client, ui part resolvers, and MCP Apps host bridge wrapper since INC-00e; grows through
  later increments): HAL client, local-first store
  and sync engine, board and capability models, XState machines, `when` clause evaluator, RFC 9457
  handling, AG-UI stream client, MCP Apps host bridge wrapper. Plain TypeScript, no framework.
- **[`elements`](elements/README.md)** (since INC-04d): the built in gadgets as custom elements, built
  with Lit, charts on Chart.js. `<armature-board>`, `<armature-gadget-host>`, `<armature-assistant>`,
  `<armature-help>`, and `<armature-problem>` come later.

Both hosts, `web/hosts/react` and `web/hosts/angular`, are thin shells over these: `core` holds the
behavior and `elements` draws every built in gadget except Text, which each host still draws itself.
