import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { helpPagePath, helpPanelLinks, settingsTabHelp } from "./help-panel-links.js";

const SITE = "https://jayhamilton.github.io/armature/";

describe("links in a gadget's help page, as the help panel shows it", () => {
  it("points a page on the guides site at that site, in a new tab", () => {
    assert.equal(
      helpPanelLinks('<p>See <a href="../tasks/connect-a-gadget-to-data.md">Connect a gadget to data</a>.</p>', SITE),
      '<p>See <a target="_blank" rel="noopener noreferrer" href="https://jayhamilton.github.io/armature/tasks/connect-a-gadget-to-data">Connect a gadget to data</a>.</p>'
    );
  });

  it("keeps a heading on that page, and resolves a page beside this one", () => {
    assert.match(helpPanelLinks('<a href="table.md#columns">Table</a>', SITE), /href="https:\/\/jayhamilton\.github\.io\/armature\/gadgets\/table#columns"/);
  });

  it("follows a guides site set elsewhere, as VITE_HELP_URL or HELP_URL can", () => {
    assert.match(helpPanelLinks('<a href="../tasks/pin-an-answer.md">Pin</a>', "https://help.example.com/"), /href="https:\/\/help\.example\.com\/tasks\/pin-an-answer"/);
  });

  it("opens another site in a new tab without changing its address", () => {
    assert.equal(
      helpPanelLinks('<a href="https://undraw.co" title="unDraw">unDraw</a>', SITE),
      '<a target="_blank" rel="noopener noreferrer" href="https://undraw.co" title="unDraw">unDraw</a>'
    );
  });

  it("leaves a link within the page, an address on this app, and mailto alone", () => {
    for (const html of ['<a href="#settings">Settings</a>', '<a href="/boards">Boards</a>', '<a href="mailto:a@example.com">Mail</a>']) {
      assert.equal(helpPanelLinks(html, SITE), html);
    }
  });
});

describe("where a help topic's page lives", () => {
  it("puts a gadget's page under gadgets/ and a Settings tab's under settings/", () => {
    assert.equal(helpPagePath("table"), "gadgets/");
    assert.equal(helpPagePath("settings/endpoints"), "settings/");
  });

  it("points a Settings tab page's links at the guides site", () => {
    assert.match(
      helpPanelLinks('<a href="../tasks/define-an-endpoint.md">Define an endpoint</a>', SITE, helpPagePath("settings/endpoints")),
      /href="https:\/\/jayhamilton\.github\.io\/armature\/tasks\/define-an-endpoint"/
    );
  });
});

describe("the help on a tab of the Settings dialog", () => {
  it("names the tab and points at its page", () => {
    assert.deepEqual(settingsTabHelp("Endpoints"), { title: "Endpoints tab", helpTopic: "settings/endpoints" });
    assert.deepEqual(settingsTabHelp("Capabilities"), { title: "Capabilities tab", helpTopic: "settings/capabilities" });
  });
});
