// Reads the part of PlantUML the sources in docs/ use, and refuses a line it does not know, so a drawing never leaves
// something out quietly. Four kinds: graph (C4 and plain boxes), modules (Spring Modulith's), sequence, state, class.
const IGNORED = /^(@startuml|@enduml|!pragma|!include|skinparam|hide |set separator|top to bottom|SHOW_LEGEND|Add(Element|Rel)Tag\(|$)/;

/** The arguments of a C4 macro; named ones ($techn="...") become properties. */
function args(text) {
  const positional = [];
  const named = {};
  for (const match of text.matchAll(/\s*(?:\$(\w+)=)?(?:"([^"]*)"|([^,"]+))\s*(?:,|$)/g)) {
    const value = match[2] ?? match[3].trim();
    if (match[1]) named[match[1]] = value;
    else positional.push(value);
  }
  return { positional, named };
}

/**
 * A view is part of a larger diagram: it includes that source, removes everything, and restores the boxes it shows.
 * The lines between those boxes come along, so a view cannot disagree with the whole.
 */
function view(lines, base, file) {
  const restored = lines.filter((line) => line.startsWith('restore ')).map((line) => line.slice(8).trim());
  const unknown = restored.filter((id) => !base.nodes.some((node) => node.id === id));
  const other = lines.filter((line) => line && !/^(@startuml|@enduml|!include|title |remove \*$|restore )/.test(line));
  if (unknown.length || other.length) throw new Error(`${file}: draw.mjs does not understand: ${[...unknown.map((id) => `restore ${id}`), ...other].join('; ')}`);
  const nodes = base.nodes.filter((node) => restored.includes(node.id));
  return { ...base, nodes, edges: base.edges.filter((edge) => restored.includes(edge.from) && restored.includes(edge.to)),
    groups: base.groups.filter((group) => nodes.some((node) => node.group === group.id)) };
}

/** @param load reads a source next to this one, for a view of it */
export function parse(source, file, load) {
  const lines = source.split(/\r?\n/).map((line) => line.trim()).filter((line) => !line.startsWith("'"));
  const title = (lines.find((line) => line.startsWith('title ')) ?? '').slice(6).replace(/<\/?size[^>]*>/g, '');
  const about = source.split(/\r?\n/).filter((line) => line.startsWith("'")).map((line) => line.slice(1).trim()).join(' ');
  const whole = lines.find((line) => /^!include \w[\w-]*\.puml$/.test(line))?.slice(9);
  if (whole) return { ...view(lines, load(whole), file), title, about };
  const body = withoutStyle(lines).filter((line) => !line.startsWith('title ') && !IGNORED.test(line));
  const fail = (line) => { throw new Error(`${file}: draw.mjs does not understand: ${line}`); };
  const has = (pattern) => body.some((line) => pattern.test(line));
  let kind = 'graph';
  let content;
  if (has(/^(participant|actor)\s/)) [kind, content] = ['sequence', sequence(body, fail)];
  else if (has(/^\[\*\]/)) [kind, content] = ['state', state(body, fail)];
  else if (has(/^(class|interface|enum)\s/)) [kind, content] = ['class', classes(body, fail)];
  else content = graph(body, fail);
  if (lines.includes('set separator none')) kind = 'modules';
  return { kind, title, about, ...content };
}

function withoutStyle(lines) {
  let inside = false;
  return lines.filter((line) => {
    if (line === '<style>') inside = true;
    const keep = !inside;
    if (line === '</style>') inside = false;
    return keep;
  });
}

const COLORS = { '#303F9F': 'actor', '#C5CAE9': 'accent', '#ECEFF1': 'external', '#E0F2F1': 'store', '#FFFFFF': 'option' };

function graph(body, fail) {
  const nodes = [];
  const edges = [];
  const groups = [];
  const open = [];
  for (const line of body) {
    let match;
    if (line === '}') open.pop();
    else if ((match = line.match(/^(System|Container)_Boundary\((.*)\)\s*\{$/))) {
      const [id, name] = args(match[2]).positional;
      groups.push({ id, name });
      open.push(id);
    } else if ((match = line.match(/^(Person|System|Container|Component)(Db)?(_Ext)?\((.*)\)$/))) {
      const { positional: [id, name, third = '', fourth = ''], named } = args(match[4]);
      const detailed = match[1] === 'Container' || match[1] === 'Component';
      nodes.push({ id, name, tech: named.techn ?? (detailed ? third : ''), text: detailed ? fourth : third, group: open.at(-1),
        look: named.tags === 'option' ? 'option' : match[1] === 'Person' ? 'person' : match[2] ? 'store' : match[3] ? 'external' : match[1] === 'System' ? 'accent' : 'plain' });
    } else if ((match = line.match(/^Rel(?:_[UDLR])?\((.*)\)$/))) {
      const { positional: [from, to, label, tech = ''], named } = args(match[1]);
      edges.push({ from, to, label, tech: named.techn ?? tech, dashed: named.tags === 'option' });
    } else if ((match = line.match(/^(rectangle|database) "(.*)" as (\w+)(?: (#\w+)\S*)?( \{)?$/))) {
      const text = match[2].replace(/<U\+00A0>/g, '');
      if (match[5]) {
        groups.push({ id: match[3], name: text });
        open.push(match[3]);
      } else {
        const [name, ...rest] = text.split('\\n');
        nodes.push({ id: match[3], name: name.replace(/\*\*/g, ''), tech: '', text: rest.join('\\n'), group: open.at(-1),
          look: match[1] === 'database' ? 'store' : COLORS[match[4]] ?? 'plain' });
      }
    } else if ((match = line.match(/^(\w+) (-->|\.\.>|-\[hidden\]->) (\w+)(?: : (.*))?$/))) {
      if (match[2] !== '-[hidden]->') edges.push({ from: match[1], to: match[3], label: match[4] ?? '', tech: '', dashed: match[2] === '..>' });
    } else fail(line);
  }
  return { nodes, edges, groups: groups.filter((group) => nodes.some((node) => node.group === group.id)) };
}

function sequence(body, fail) {
  const people = [];
  const steps = [];
  let note;
  const known = (id) => people.some((person) => person.id === id);
  for (const line of body) {
    let match;
    if (note) {
      if (line === 'end note') note = undefined;
      else note.text += (note.text ? '\\n' : '') + line;
    } else if ((match = line.match(/^(participant|actor|database) (?:"(.*)" as (\w+)|(\w+))$/))) {
      const [name, ...rest] = (match[2] ?? match[4]).split('\\n');
      people.push({ id: match[3] ?? match[4], kind: match[1], name, under: rest });
    } else if ((match = line.match(/^(\w+) (->|-->|<-) (\w+) : (.*)$/)) && known(match[1]) && known(match[3])) {
      const back = match[2] === '<-';
      steps.push({ type: 'message', from: back ? match[3] : match[1], to: back ? match[1] : match[3], text: match[4], reply: match[2] === '-->' });
    } else if ((match = line.match(/^== (.*) ==$/))) steps.push({ type: 'section', text: match[1] });
    else if ((match = line.match(/^(alt|else)(?: (.*))?$/))) steps.push({ type: match[1], text: match[2] ?? '' });
    else if (line === 'end') steps.push({ type: 'end' });
    else if ((match = line.match(/^note (over|right of|left of) (\w+)(?:, (\w+))?(?: : (.*))?$/))) {
      const step = { type: 'note', side: match[1], from: match[2], to: match[3] ?? match[2], text: match[4] ?? '' };
      steps.push(step);
      if (match[4] === undefined) note = step;
    } else fail(line);
  }
  return { people, steps };
}

function state(body, fail) {
  const root = { nodes: [], edges: [] };
  const stack = [root];
  const find = (id) => {
    const here = stack.at(-1);
    const name = id === '[*]' ? '*' : id;
    let node = stack.flatMap((level) => level.nodes).find((one) => one.id === name && (name !== '*' || here.nodes.includes(one)));
    if (!node) here.nodes.push(node = { id: name, name: id, text: '' });
    return node;
  };
  for (const line of body) {
    let match;
    if ((match = line.match(/^state (\w+) \{$/))) {
      const node = find(match[1]);
      node.inside = { nodes: [], edges: [] };
      stack.push(node.inside);
    } else if (line === '}') stack.pop();
    else if ((match = line.match(/^(\[\*\]|\w+) --> (\[\*\]|\w+)(?: : (.*))?$/))) {
      find(match[1]);
      find(match[2]);
      stack.at(-1).edges.push({ from: match[1] === '[*]' ? '*' : match[1], to: match[2], label: match[3] ?? '' });
    } else if ((match = line.match(/^(\w+) : (.*)$/))) find(match[1]).text = match[2];
    else fail(line);
  }
  return root;
}

function classes(body, fail) {
  const nodes = [];
  const edges = [];
  let current;
  for (const line of body) {
    let match;
    if (current) {
      if (line === '}') current = undefined;
      else current.members.push(line);
    } else if ((match = line.match(/^(class|interface|enum) (?:"(.*?)" as (\w+)|(\w+))(?: <<(.*?)>>)?( \{)?$/))) {
      const node = { id: match[3] ?? match[4], name: match[2] ?? match[4], kind: match[1], role: match[5] ?? '', members: [], notes: [] };
      nodes.push(node);
      if (match[6]) current = node;
    } else if ((match = line.match(/^note (?:right|left) of (\w+) : (.*)$/))) nodes.find((node) => node.id === match[1]).notes.push(match[2]);
    else if ((match = line.match(/^(\w+) (<\|\.\.|-->|\.\.>|o-->|o--)(?: "(.*?)")? (\w+)(?: : (.*))?$/))) {
      const arrow = match[2];
      edges.push({ from: match[1], to: match[4], label: [match[5], match[3] && 'many'].filter(Boolean).join(', '), dashed: arrow.includes('.'),
        start: arrow.startsWith('<|') ? 'triangle' : arrow.startsWith('o') ? 'diamond' : undefined, end: arrow.endsWith('>') ? 'arrow' : undefined });
    } else fail(line);
  }
  return { nodes, edges };
}
