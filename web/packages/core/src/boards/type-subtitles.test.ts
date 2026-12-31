import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { describe, it } from "node:test";

import { libraryPurpose, sentenceTitle, shownSubtitle } from "./type-subtitles.js";

describe("a gadget's subtitle on its card", () => {
  it("is left out when it is only the one its type came with, old or new", () => {
    assert.equal(shownSubtitle("Vertical bar chart", "BarChartComponent"), "");
    assert.equal(shownSubtitle("Compare amounts side by side", "BarChartComponent"), "");
    assert.equal(shownSubtitle("This week", "BarChartComponent"), "This week");
    assert.equal(shownSubtitle("Vertical bar chart", "TableComponent"), "Vertical bar chart");
    assert.equal(shownSubtitle(undefined, "TableComponent"), "");
  });

  it("knows the subtitle every built in type has in both hosts' libraries", () => {
    for (const file of [
      "../../../../hosts/react/public/assets/api/library.json",
      "../../../../hosts/react/public/assets/api/library-prod.json",
      "../../../../hosts/angular/src/assets/api/library.json",
      "../../../../hosts/angular/src/assets/api/library-prod.json",
    ]) {
      const types = JSON.parse(readFileSync(new URL(file, import.meta.url), "utf8")) as { componentType: string; subtitle: string }[];
      for (const type of types) {
        assert.equal(type.subtitle, libraryPurpose(type.componentType), `${file}: ${type.componentType}`);
      }
    }
  });

  it("titles in Add gadget read as sentences", () => {
    assert.equal(sentenceTitle("Bar Chart"), "Bar chart");
    assert.equal(sentenceTitle("Charges by service"), "Charges by service");
    assert.equal(sentenceTitle("MCP App"), "MCP app");
    assert.equal(sentenceTitle("Top KPI Cards"), "Top KPI cards");
  });
});
