// Lays a graph out in rows (Sugiyama's method): rank the nodes, order each row to cross few lines, place them, and
// route every line through the gaps between rows with square, rounded turns.
//
// A node is { id, w, h, band }: rows of a lower band come first, so what surrounds a system sits above or below it.
// An edge is { from, to } and may have { label: { w, h } }, which gets room of its own.
const GAP = 34;
const TRACK = 12;

export function layout(nodes, edges, { maxWidth = 1260, pad = 30 } = {}) {
  const byId = new Map(nodes.map((node) => [node.id, node]));
  for (const edge of edges) for (const end of [edge.from, edge.to]) if (!byId.has(end)) throw new Error(`No box called ${end}`);
  const links = acyclic(nodes, edges.filter((edge) => edge.from !== edge.to));
  rank(nodes, links, maxWidth);

  // With labels, every second row holds them.
  const labelled = links.some((link) => link.edge.label);
  if (labelled) for (const node of nodes) node.rank *= 2;
  const rows = [];
  const put = (item) => (rows[item.rank] ??= []).push(item);
  nodes.forEach(put);
  for (const link of links) {
    const [top, bottom] = [byId.get(link.top), byId.get(link.bottom)];
    link.path = [top];
    const middle = link.edge.label ? (link.up ? bottom.rank - 1 : top.rank + 1) : -1;
    for (let at = top.rank + 1; at < bottom.rank; at++) {
      const label = at === middle ? link.edge.label : undefined;
      const point = { rank: at, w: label ? label.w : 10, h: label ? label.h : 0, point: true, label, band: 0 };
      put(point);
      link.path.push(point);
    }
    link.path.push(bottom);
  }
  for (let at = 0; at < rows.length; at++) rows[at] ??= [];
  const pairs = links.flatMap((link) => link.path.slice(1).map((item, at) => ({ link, above: link.path[at], below: item })));
  for (const row of rows) for (const item of row) Object.assign(item, { ups: [], downs: [] });
  for (const pair of pairs) {
    pair.above.downs.push(pair);
    pair.below.ups.push(pair);
  }
  order(rows, pairs);
  place(rows);
  straighten(links);
  ports(rows);
  return finish(rows, pairs, links, nodes, pad);
}

/** Turns the edges that would close a circle around; they are drawn upwards. */
function acyclic(nodes, edges) {
  const band = new Map(nodes.map((node) => [node.id, node.band ?? 0]));
  const links = edges.map((edge) => ({ edge, up: band.get(edge.from) > band.get(edge.to) }));
  for (const link of links) [link.top, link.bottom] = link.up ? [link.edge.to, link.edge.from] : [link.edge.from, link.edge.to];
  const seen = new Map();
  const visit = (id) => {
    seen.set(id, 'open');
    for (const link of links.filter((one) => one.top === id)) {
      if (seen.get(link.bottom) === 'open') {
        [link.top, link.bottom] = [link.bottom, link.top];
        link.up = !link.up;
      } else if (!seen.has(link.bottom)) visit(link.bottom);
    }
    seen.set(id, 'done');
  };
  for (const node of nodes) if (!seen.has(node.id)) visit(node.id);
  return links;
}

function rank(nodes, links, maxWidth) {
  const ranks = new Map();
  let first = 0;
  for (const band of [...new Set(nodes.map((node) => node.band ?? 0))].sort((a, b) => a - b)) {
    const members = nodes.filter((node) => (node.band ?? 0) === band);
    const ids = new Set(members.map((node) => node.id));
    const inside = links.filter((link) => ids.has(link.top) && ids.has(link.bottom));
    const depth = new Map();
    const deep = (id) => {
      if (!depth.has(id)) depth.set(id, Math.max(0, ...inside.filter((link) => link.bottom === id).map((link) => deep(link.top) + 1)));
      return depth.get(id);
    };
    members.forEach((node) => deep(node.id));
    // A node nothing points to goes just above what it points to.
    for (const { id } of members) {
      const below = inside.filter((link) => link.top === id).map((link) => depth.get(link.bottom));
      if (below.length && !inside.some((link) => link.bottom === id)) depth.set(id, Math.min(...below) - 1);
    }
    for (let at = 0; at <= Math.max(...depth.values()); at++) {
      const here = members.filter((one) => depth.get(one.id) === at);
      if (!here.length) continue;
      // Too many for one row: as many rows as it takes, evenly filled.
      const count = Math.ceil(here.reduce((sum, node) => sum + node.w + GAP, 0) / maxWidth);
      const each = Math.ceil(here.length / count);
      here.forEach((node, i) => ranks.set(node.id, first + Math.floor(i / each)));
      first += Math.ceil(here.length / each);
    }
  }
  for (const node of nodes) node.rank = ranks.get(node.id);
}

function order(rows, pairs) {
  const index = () => rows.forEach((row) => row.forEach((item, at) => { item.at = at; }));
  const crossings = () => {
    let count = 0;
    for (const row of rows) {
      const here = row.flatMap((item) => item.downs);
      for (let a = 0; a < here.length; a++) {
        for (let b = a + 1; b < here.length; b++) {
          if ((here[a].above.at - here[b].above.at) * (here[a].below.at - here[b].below.at) < 0) count++;
        }
      }
    }
    return count;
  };
  index();
  let best = { count: crossings(), rows: rows.map((row) => [...row]) };
  for (let sweep = 0; sweep < 40 && best.count > 0; sweep++) {
    const down = sweep % 2 === 0;
    for (const row of down ? rows : [...rows].reverse()) {
      for (const item of row) {
        const near = (down ? item.ups : item.downs).map((pair) => (down ? pair.above.at : pair.below.at));
        item.key = near.length ? near.reduce((a, b) => a + b, 0) / near.length : item.at;
      }
      row.sort((a, b) => a.key - b.key || a.at - b.at);
      row.forEach((item, at) => { item.at = at; });
    }
    // Swap neighbors while that helps.
    for (const row of rows) {
      for (let at = 0; at + 1 < row.length; at++) {
        const between = (a, b) => ['ups', 'downs'].reduce((sum, side) => sum + a[side].reduce((inner, p) => inner + b[side].filter((q) =>
          (side === 'ups' ? p.above.at > q.above.at : p.below.at > q.below.at)).length, 0), 0);
        if (between(row[at], row[at + 1]) > between(row[at + 1], row[at])) {
          [row[at], row[at + 1]] = [row[at + 1], row[at]];
          row[at].at = at;
          row[at + 1].at = at + 1;
        }
      }
    }
    const count = crossings();
    if (count < best.count) best = { count, rows: rows.map((row) => [...row]) };
  }
  best.rows.forEach((row, at) => { rows[at] = row; });
  index();
}

/** Gives each row the positions nearest to where its lines want it, keeping the order and the gaps. */
function place(rows) {
  const gap = (a, b) => (a.w + b.w) / 2 + (a.point && b.point ? 8 : a.point || b.point ? 18 : GAP);
  for (const row of rows) {
    let x = 0;
    row.forEach((item, at) => { x += at ? gap(row[at - 1], item) : 0; item.x = x; });
    for (const item of row) item.x -= x / 2;
  }
  for (let round = 0; round < 120; round++) {
    const down = round % 2 === 0;
    for (const row of down ? rows : [...rows].reverse()) {
      const blocks = [];
      let offset = 0;
      row.forEach((item, at) => {
        offset += at ? gap(row[at - 1], item) : 0;
        const pulls = [...item.ups.map((pair) => pair.above), ...item.downs.map((pair) => pair.below)];
        let sum = 0;
        let weight = 0;
        for (const other of pulls) {
          const force = item.point && other.point ? 30 : item.point || other.point ? 2 : 1;
          sum += other.x * force;
          weight += force;
        }
        const wish = weight ? sum / weight : item.x;
        let block = { wish: wish - offset, weight: weight || 0.1, items: [[item, offset]] };
        while (blocks.length && blocks.at(-1).wish > block.wish) {
          const last = blocks.pop();
          const total = last.weight + block.weight;
          block = { wish: (last.wish * last.weight + block.wish * block.weight) / total, weight: total, items: [...last.items, ...block.items] };
        }
        blocks.push(block);
      });
      for (const block of blocks) for (const [item, shift] of block.items) item.x = block.wish + shift;
    }
  }
}

/** Takes the small kinks out of a line that passes several rows: where it hardly moves, it does not move. */
function straighten(links) {
  for (const { path } of links) {
    let run = [];
    const settle = () => {
      const x = (run.find((item) => item.label) ?? run[Math.floor(run.length / 2)])?.x;
      for (const item of run) item.x = x;
      run = [];
    };
    for (const item of path.slice(1, -1)) {
      if (run.length && Math.abs(run[0].x - item.x) > 11) settle();
      run.push(item);
    }
    settle();
  }
}

/** Spreads the lines that leave or enter a box along its edge, in the order of where they go. */
function ports(rows) {
  for (const row of rows) {
    for (const item of row) {
      for (const [side, far, mine] of [['downs', 'below', 'x1'], ['ups', 'above', 'x2']]) {
        const lines = [...item[side]].sort((a, b) => a[far].x - b[far].x);
        const step = Math.min(24, (item.w - 36) / Math.max(1, lines.length - 1));
        lines.forEach((pair, at) => { pair[mine] = item.point ? item.x : item.x + (at - (lines.length - 1) / 2) * step; });
        // One line alone may leave from where it arrives, so it runs straight.
        if (!item.point && lines.length === 1) {
          const goal = lines[0][far].point || lines[0][far][side === 'downs' ? 'ups' : 'downs'].length === 1 ? lines[0][far].x : lines[0][mine];
          if (Math.abs(goal - item.x) < item.w / 2 - 22) lines[0][mine] = goal;
        }
      }
    }
  }
  // An end on a box moves a little to meet a line that is nearly above or below it, if no other line is in the way.
  const free = (item, side, mine, pair, x) => Math.abs(x - item.x) < item.w / 2 - 14
    && item[side].every((other) => other === pair || (Math.abs(other[mine] - x) > 18 && (other[mine] < x) === (other[mine] < pair[mine])));
  for (const pair of rows.flatMap((row) => row.flatMap((item) => item.downs))) {
    if (pair.x1 === pair.x2 || Math.abs(pair.x1 - pair.x2) > 26) continue;
    if (!pair.above.point && free(pair.above, 'downs', 'x1', pair, pair.x2)) pair.x1 = pair.x2;
    else if (!pair.below.point && free(pair.below, 'ups', 'x2', pair, pair.x1)) pair.x2 = pair.x1;
  }
}

function finish(rows, pairs, links, nodes, pad) {
  let y = 0;
  rows.forEach((row, at) => {
    const height = Math.max(0, ...row.map((item) => item.h));
    for (const item of row) {
      if (!item.point) item.h = item.stretch === false ? item.h : height;
      item.top = y;
      item.rowHeight = height;
      if (item.stretch === false || item.point) item.top = y + (height - item.h) / 2;
    }
    y += height;
    // Each line that moves sideways in this gap gets a track no other line overlaps.
    const moving = row.flatMap((item) => item.downs).filter((pair) => pair.x1 !== pair.x2);
    const tracks = [];
    const rightward = moving.filter((pair) => pair.x2 > pair.x1).sort((a, b) => b.x1 - a.x1);
    const leftward = moving.filter((pair) => pair.x2 < pair.x1).sort((a, b) => a.x1 - b.x1);
    for (const pair of [...rightward, ...leftward]) {
      const [low, high] = [Math.min(pair.x1, pair.x2) - 9, Math.max(pair.x1, pair.x2) + 9];
      // It must also stay clear of lines already placed whose upright parts it would run along.
      let track = 0;
      while (tracks[track]?.some(([l, h]) => low < h && high > l)) track++;
      (tracks[track] ??= []).push([low, high]);
      pair.track = track;
    }
    if (at < rows.length - 1) {
      const next = rows[at + 1];
      const passing = (one) => one.every((item) => item.point && !item.label);
      const labels = [row, next].some((one) => one.some((item) => item.label));
      const edgePad = passing(row) || passing(next) ? 9 : labels ? Math.min(pad, 16) : pad;
      // Leaving a system's frame, or entering one, takes a little more.
      const tail = Math.max(0, ...row.map((item) => item.tail ?? 0));
      const head = Math.max(0, ...next.map((item) => item.head ?? 0));
      for (const pair of moving) pair.bend = y + tail + edgePad + pair.track * TRACK;
      y += tail + edgePad * 2 + Math.max(0, tracks.length - 1) * TRACK + head;
    }
  });
  const routes = links.map((link) => {
    const points = [];
    link.path.slice(1).forEach((item, at) => {
      const pair = pairs.find((one) => one.link === link && one.above === link.path[at] && one.below === item);
      points.push([pair.x1, at ? pair.above.top : pair.above.top + pair.above.h]);
      if (pair.x1 !== pair.x2) points.push([pair.x1, pair.bend], [pair.x2, pair.bend]);
      points.push([pair.x2, item.top]);
    });
    if (link.up) points.reverse();
    const at = link.path.find((item) => item.label);
    return { edge: link.edge, points: tidy(points), label: at && { x: at.x, y: at.top + at.h / 2 } };
  });
  const xs = [...rows.flat().flatMap((item) => [item.x - item.w / 2, item.x + item.w / 2]), ...routes.flatMap((route) => route.points.map(([x]) => x))];
  const left = Math.min(...xs);
  for (const node of nodes) node.left = node.x - node.w / 2 - left;
  for (const route of routes) {
    for (const point of route.points) point[0] -= left;
    if (route.label) route.label.x -= left;
  }
  return { width: Math.max(...xs) - left, height: y, routes };
}

/** Drops the points on a straight line. */
function tidy(points) {
  const kept = [];
  for (const point of points) {
    const [a, b] = kept.slice(-2);
    if (b && b[0] === point[0] && b[1] === point[1]) continue;
    if (a && b && ((a[0] === b[0] && b[0] === point[0]) || (a[1] === b[1] && b[1] === point[1]))) kept.pop();
    kept.push([...point]);
  }
  return kept;
}
