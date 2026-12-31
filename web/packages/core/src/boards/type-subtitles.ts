/**
 * The subtitles the gadget library gives each built in type, which name the type ("Vertical bar chart") or say what it is
 * for ("Compare amounts side by side"). They belong in Add gadget, not on a board: a gadget made from the library, by a
 * person or the assistant, starts with one, and on its card it says nothing a reader needs (SPEC-INC-21, 21b). A card
 * shows only a subtitle someone wrote.
 */
const TYPE_SUBTITLES: Readonly<Record<string, readonly string[]>> = {
  BarChartComponent: ["Vertical bar chart", "Compare amounts side by side"],
  AreaChartComponent: ["Multi-series area chart", "See totals rise and fall over time"],
  PieChartComponent: ["Proportional data chart", "Show how a whole splits into parts"],
  BubbleChartComponent: ["X/Y/size scatter chart", "Compare things on three measures at once"],
  NumberCardComponent: ["KPI metric cards", "A few headline numbers together"],
  LineChartComponent: ["Multi-series line chart", "Follow a trend over time"],
  TableComponent: ["Tabular data", "Rows and columns, like a spreadsheet"],
  StatisticComponent: ["Single metric", "One number that matters, with its change"],
  TextComponent: ["Markdown text block", "Notes, headings, and lists"],
  VideoComponent: ["YouTube video player", "Play a YouTube video"],
  IllustrationComponent: ["unDraw illustration", "A picture to set the tone"],
};

/** The library's subtitle for a built in type today; undefined for a type it does not have. */
export function libraryPurpose(componentType: string): string | undefined {
  return TYPE_SUBTITLES[componentType]?.[1];
}

/** The subtitle a gadget's card shows: its own, or none when it is only the one its type came with. */
export function shownSubtitle(subtitle: string | undefined, componentType: string): string {
  const own = (subtitle ?? "").trim();
  return (TYPE_SUBTITLES[componentType] ?? []).includes(own) ? "" : own;
}

/** A library title as a sentence: "Bar Chart" as "Bar chart". Capitals that start a word mid title only; "MCP App" stays. */
export function sentenceTitle(title: string): string {
  return title.replace(/ ([A-Z])(?=[a-z])/g, (_, first: string) => ` ${first.toLowerCase()}`);
}
