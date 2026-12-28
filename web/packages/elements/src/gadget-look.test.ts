import { test } from "node:test";
import assert from "node:assert/strict";
import { gadgetLook } from "./gadget-look.js";

test("a gadget's color follows its title, not its case or its type", () => {
  const bar = gadgetLook("BarChartComponent", { title: "Visitors by day" });
  assert.match(bar.subject, /^var\(--app-subject-[1-5]\)$/);
  assert.equal(gadgetLook("LineChartComponent", { title: " visitors by day" }).subject, bar.subject);
  const colors = new Set(["Revenue", "Orders", "Page load", "Charges", "Servers", "Visitors", "Backups", "Returns"].map((title) => gadgetLook("TableComponent", { title }).subject));
  assert.ok(colors.size >= 4, `eight titles share ${colors.size} colors`);
});

test("a statistic's chosen color wins over its title, and only single figures and notes are tinted", () => {
  assert.equal(gadgetLook("StatisticComponent", { title: "Revenue", statTheme: "purple" }).subject, "var(--app-subject-3)");
  assert.equal(gadgetLook("StatisticComponent", { title: "Revenue", statTheme: "brand" }).subject, gadgetLook("TableComponent", { title: "Revenue" }).subject);
  assert.equal(gadgetLook("StatisticComponent", {}).tinted, true);
  assert.equal(gadgetLook("TextComponent", {}).tinted, true);
  assert.equal(gadgetLook("BarChartComponent", {}).tinted, false);
});
