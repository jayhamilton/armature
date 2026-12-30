import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { assistantReplyLinks, headingAnchor, helpLinkTarget, helpPanelTarget, helpSourcesOf, type HelpSources } from "./help-sources.js";

const SITE = "https://jayhamilton.github.io/armature/";

const sources: HelpSources = {
  cited: [
    {
      title: "Share a board", heading: "Share a board > Steps", href: "/help/tasks/share-a-board#steps",
      guide: "user", topic: "tasks/share-a-board", anchor: "steps", site: "tasks/share-a-board#steps",
    },
    {
      title: "Write a capability", heading: "Write a capability", href: "/help/developer/write-a-capability",
      guide: "developer", topic: "developer/write-a-capability", anchor: "", site: "developer/extend/write-a-capability",
    },
  ],
  read: [],
  invalidLinks: ["/help/tasks/no-such-page"],
};

describe("the Sources card and a reply's links (SPEC-INC-18, 18d)", () => {
  it("reads the server's part, and nothing else", () => {
    const part = { id: 1, type: "component" as const, componentType: "help-sources", payload: JSON.stringify(sources) };
    assert.deepEqual(helpSourcesOf(part), sources);
    assert.equal(helpSourcesOf({ id: 2, type: "text", text: "hi" }), undefined);
  });

  it("opens a user guide section in the help panel, at its heading", () => {
    assert.equal(
      assistantReplyLinks('<p><a href="/help/tasks/share-a-board#steps">Share a board</a></p>', sources, SITE),
      '<p><a href="#help:tasks/share-a-board@steps">Share a board</a></p>',
    );
    assert.deepEqual(helpPanelTarget("#help:tasks/share-a-board@steps"), { topic: "tasks/share-a-board", anchor: "steps" });
    assert.deepEqual(helpPanelTarget("#help:problems/board-read-only@"), { topic: "problems/board-read-only", anchor: "" });
    assert.equal(helpPanelTarget("https://example.com"), undefined);
    assert.deepEqual(helpLinkTarget("/help/problems/board-read-only"), { topic: "problems/board-read-only", anchor: "" });
    assert.equal(helpLinkTarget("/help/../secrets"), undefined);
  });

  it("opens a developer guide section on the guides site, in a new tab", () => {
    assert.equal(
      assistantReplyLinks('<a href="/help/developer/write-a-capability">Write one</a>', sources, SITE),
      '<a target="_blank" rel="noopener noreferrer" href="https://jayhamilton.github.io/armature/developer/extend/write-a-capability">Write one</a>',
    );
  });

  it("shows a link to a section the guides do not have, or to nowhere it can open, as its words", () => {
    assert.equal(assistantReplyLinks('<a href="/help/tasks/no-such-page">this page</a>', sources, SITE), "this page");
    assert.equal(assistantReplyLinks('<a href="javascript:alert(1)">x</a>', sources, SITE), "x");
    assert.equal(
      assistantReplyLinks('<a href="https://example.com/a">out</a>', undefined, SITE),
      '<a target="_blank" rel="noopener noreferrer" href="https://example.com/a">out</a>',
    );
  });

  it("gives a heading the id the guides site gives it", () => {
    assert.equal(headingAnchor("Who can see it?"), "who-can-see-it");
    assert.equal(headingAnchor("Change a board's layout"), "change-a-boards-layout");
    assert.equal(headingAnchor("arm:activate"), "armactivate");
  });
});
