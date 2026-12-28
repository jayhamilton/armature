import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { buildAgentRequest, type ConversationMessage } from "./build-agent-request.js";

describe("buildAgentRequest", () => {
  it("names the open board by its address on the server", () => {
    assert.equal(buildAgentRequest("Hi", { id: 7, title: "Ops", href: "/board/b-1" }, []).boardContext?.boardHref, "/board/b-1");
    assert.equal(buildAgentRequest("Hi", undefined, []).boardContext?.boardHref, undefined);
  });

  it("tells only the end of the conversation, without empty messages, and not too much of any", () => {
    const said: ConversationMessage[] = Array.from({ length: 9 }, (_, n) => ({
      role: n % 2 === 0 ? ("user" as const) : ("assistant" as const),
      content: `m${n}`,
    }));
    const { history } = buildAgentRequest("Put that in the text gadget", undefined, [], [
      ...said,
      { role: "assistant", content: " " },
      { role: "assistant", content: "x".repeat(5000) },
    ]);
    assert.deepEqual(history?.slice(0, 5).map((message) => message.text), ["m4", "m5", "m6", "m7", "m8"]);
    assert.equal(history?.[5]?.text.length, 2000);
  });
});
