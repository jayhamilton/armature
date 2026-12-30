import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { describe, it } from "node:test";

import { setsCardSettings, TRANSPARENT_BACKGROUND, withCardSettings } from "./card-settings.js";

interface Page {
  displayName?: string;
  groupId?: string;
  properties: { key: string; value?: unknown }[];
}

const configuration = (): Page => ({
  displayName: "Configuration",
  groupId: "config",
  properties: [{ key: "title", value: "Sales" }],
});
const data = (): Page => ({ displayName: "Data", groupId: "data", properties: [{ key: "chartData", value: [] }] });
const keys = (page: Page) => page.properties.map((property) => property.key);

describe("a gadget's card settings", () => {
  it("are added at the end of the Configuration tab, unticked", () => {
    const pages = withCardSettings([data(), configuration()]);
    assert.deepEqual(keys(pages[1]!), ["title", "section-card", TRANSPARENT_BACKGROUND]);
    assert.deepEqual(keys(pages[0]!), ["chartData"]);
    assert.equal(pages[1]!.properties.at(-1)!.value, false);
  });

  it("go on the first tab when none is the Configuration tab, and on a tab of their own when there is none", () => {
    assert.deepEqual(keys(withCardSettings([data()])[0]!), ["chartData", "section-card", TRANSPARENT_BACKGROUND]);
    const alone = withCardSettings<Page>([]);
    assert.equal(alone.length, 1);
    assert.equal(alone[0]!.displayName, "Configuration");
    assert.deepEqual(keys(alone[0]!), ["section-card", TRANSPARENT_BACKGROUND]);
    assert.equal(withCardSettings<Page>(undefined).length, 1);
  });

  it("are not added twice, and the pages given are not changed", () => {
    const given = [configuration()];
    const once = withCardSettings(given);
    assert.equal(given[0]!.properties.length, 1);
    const twice = withCardSettings(once);
    assert.equal(twice[0], once[0]);
    assert.equal(twice[0]!.properties.length, 3);
  });

  it("keep a value a gadget already has", () => {
    const ticked = withCardSettings([configuration()]);
    ticked[0]!.properties.at(-1)!.value = true;
    assert.equal(withCardSettings(ticked)[0]!.properties.at(-1)!.value, true);
  });

  it("are said to be set only by values that name them", () => {
    assert.equal(setsCardSettings({ [TRANSPARENT_BACKGROUND]: false }), true);
    assert.equal(setsCardSettings({ title: "Sales" }), false);
  });

  it("are in every built in type of both hosts' libraries already, the same as here", () => {
    const expected = withCardSettings<Page>([]).at(0)!.properties;
    for (const file of [
      "../../../../hosts/react/public/assets/api/library.json",
      "../../../../hosts/react/public/assets/api/library-prod.json",
      "../../../../hosts/angular/src/assets/api/library.json",
      "../../../../hosts/angular/src/assets/api/library-prod.json",
      "../../../../../backend/src/main/resources/gadgets/mcp-app-gadget.json",
    ]) {
      const read = JSON.parse(readFileSync(new URL(file, import.meta.url), "utf8")) as
        | { componentType: string; propertyPages: { groupId: string; properties: { key: string }[] }[] }
        | { componentType: string; propertyPages: { groupId: string; properties: { key: string }[] }[] }[];
      for (const type of Array.isArray(read) ? read : [read]) {
        const page = type.propertyPages.find((one) => one.groupId === "config")!;
        assert.deepEqual(page.properties.slice(-2), expected, `${file}: ${type.componentType}`);
        assert.equal(withCardSettings(type.propertyPages)[0], type.propertyPages[0], `${file}: ${type.componentType} is left as it is`);
      }
    }
  });
});
