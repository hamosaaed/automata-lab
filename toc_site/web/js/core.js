const SVGNS = "http://www.w3.org/2000/svg";

function h(tag, attrs, ...kids) {
  const e = document.createElement(tag);
  if (attrs) for (const k in attrs) {
    if (k === "class") e.className = attrs[k];
    else if (k.startsWith("on")) e.addEventListener(k.slice(2), attrs[k]);
    else if (k === "html") e.innerHTML = attrs[k];
    else if (attrs[k] !== null && attrs[k] !== undefined && attrs[k] !== false) e.setAttribute(k, attrs[k]);
  }
  for (const c of kids.flat()) {
    if (c === null || c === undefined || c === false) continue;
    e.append(c.nodeType ? c : document.createTextNode(String(c)));
  }
  return e;
}

function sv(tag, attrs, ...kids) {
  const e = document.createElementNS(SVGNS, tag);
  if (attrs) for (const k in attrs) e.setAttribute(k, attrs[k]);
  for (const c of kids.flat()) if (c) e.append(c.nodeType ? c : document.createTextNode(String(c)));
  return e;
}

async function api(path, body) {
  const r = await fetch("/api/" + path, {
    method: body === undefined ? "GET" : "POST",
    headers: { "Content-Type": "application/json" },
    body: body === undefined ? undefined : JSON.stringify(body)
  });
  const d = await r.json();
  if (!r.ok) throw new Error(d.error || "Request failed");
  return d;
}

function errBox(host, e) {
  host.append(h("div", { class: "err" }, e.message || String(e)));
}

function labelText(label) {
  const parts = label.split(",");
  const digits = "0123456789".split("");
  if (digits.every(d => parts.includes(d))) {
    const rest = parts.filter(p => !digits.includes(p));
    return ["D"].concat(rest).join(",");
  }
  return parts.map(p => (p === "other" ? "else" : p)).join(",");
}

function drawAutomaton(m, opts) {
  opts = opts || {};
  const states = m.states;
  const accept = new Set(m.accept);
  const radius = {};
  states.forEach(s => { radius[s] = Math.min(56, Math.max(22, 9 + s.length * 4.4)); });
  const adj = {};
  states.forEach(s => (adj[s] = []));
  m.edges.forEach(e => { if (adj[e.from]) adj[e.from].push(e.to); });
  const layer = {};
  const order = [];
  const q = [m.start];
  layer[m.start] = 0;
  while (q.length) {
    const s = q.shift();
    order.push(s);
    for (const t of adj[s]) if (!(t in layer)) { layer[t] = layer[s] + 1; q.push(t); }
  }
  let maxL = Math.max(0, ...Object.values(layer));
  states.forEach(s => { if (!(s in layer)) layer[s] = maxL + 1; });
  const layers = {};
  states.forEach(s => (layers[layer[s]] = layers[layer[s]] || []).push(s));
  const cols = [];
  Object.keys(layers).map(Number).sort((a, b) => a - b).forEach(k => {
    const list = layers[k];
    for (let i = 0; i < list.length; i += 7) cols.push(list.slice(i, i + 7));
  });
  const pos = {};
  const colOf = {};
  let x = 80;
  const maxRows = Math.max(...cols.map(c => c.length));
  const rowGap = 110;
  const H = Math.max(200, maxRows * rowGap + 90);
  cols.forEach(c => {
    const w = Math.max(...c.map(s => radius[s])) ;
    c.forEach((s, i) => {
      pos[s] = { x: x, y: H / 2 + (i - (c.length - 1) / 2) * rowGap };
      colOf[s] = cols.indexOf(c);
    });
    x += w * 2 + 150;
  });
  const W = x + 30;
  const svg = sv("svg", { width: W, height: H, viewBox: "0 0 " + W + " " + H });
  const defs = sv("defs", null, sv("marker", { id: "ar" + (drawAutomaton.n = (drawAutomaton.n || 0) + 1), viewBox: "0 0 10 10", refX: "9", refY: "5", markerWidth: "8", markerHeight: "8", orient: "auto-start-reverse" }, sv("path", { d: "M0,0 L10,5 L0,10 z", fill: "#445" })));
  const mid = "url(#" + defs.firstChild.id + ")";
  svg.append(defs);
  const edgeSet = new Set(m.edges.map(e => e.from + "\u0000" + e.to));
  const eg = sv("g");
  m.edges.forEach(e => {
    const a = pos[e.from], b = pos[e.to];
    if (!a || !b) return;
    let lab = labelText(e.label);
    const full = lab;
    if (lab.length > 18) lab = lab.slice(0, 16) + "…";
    if (e.from === e.to) {
      const r = radius[e.from];
      const d = "M" + (a.x - r * 0.55) + "," + (a.y - r * 0.85) + " C" + (a.x - r * 1.5) + "," + (a.y - r * 2.8) + " " + (a.x + r * 1.5) + "," + (a.y - r * 2.8) + " " + (a.x + r * 0.55) + "," + (a.y - r * 0.85);
      eg.append(sv("g", { class: "edge" }, sv("path", { d, "marker-end": mid }), sv("text", { x: a.x, y: a.y - r * 2.25 - 6 }, lab, sv("title", null, full))));
      return;
    }
    const dx = b.x - a.x, dy = b.y - a.y;
    const dist = Math.hypot(dx, dy) || 1;
    const ux = dx / dist, uy = dy / dist;
    const rev = edgeSet.has(e.to + "\u0000" + e.from);
    const adjacent = Math.abs(colOf[e.from] - colOf[e.to]) === 1;
    let off = 0;
    if (rev) off = 30;
    else if (!adjacent || (colOf[e.from] === colOf[e.to])) off = Math.min(90, Math.max(32, dist * 0.25));
    const forward = colOf[e.to] > colOf[e.from] || (colOf[e.to] === colOf[e.from] && dy > 0);
    const sign = rev ? 1 : (forward ? -1 : 1);
    const cx = (a.x + b.x) / 2 + (-uy) * off * sign * (rev ? 1 : 1);
    const cy = (a.y + b.y) / 2 + ux * off * sign * (rev ? 1 : 1);
    const dirA = Math.hypot(cx - a.x, cy - a.y) || 1, dirB = Math.hypot(cx - b.x, cy - b.y) || 1;
    const sx = a.x + (cx - a.x) / dirA * radius[e.from], sy = a.y + (cy - a.y) / dirA * radius[e.from];
    const ex = b.x + (cx - b.x) / dirB * (radius[e.to] + 3), ey = b.y + (cy - b.y) / dirB * (radius[e.to] + 3);
    const d = off === 0 ? "M" + sx + "," + sy + " L" + ex + "," + ey : "M" + sx + "," + sy + " Q" + cx + "," + cy + " " + ex + "," + ey;
    const lx = off === 0 ? (sx + ex) / 2 : 0.25 * sx + 0.5 * cx + 0.25 * ex;
    const ly = off === 0 ? (sy + ey) / 2 : 0.25 * sy + 0.5 * cy + 0.25 * ey;
    eg.append(sv("g", { class: "edge" }, sv("path", { d, "marker-end": mid }), sv("text", { x: lx, y: ly - 5 }, lab, sv("title", null, full))));
  });
  svg.append(eg);
  const ng = sv("g");
  const nodeEls = {};
  states.forEach(s => {
    const p = pos[s], r = radius[s];
    const g = sv("g", { class: "node", "data-s": s });
    g.append(sv("circle", { class: "c", cx: p.x, cy: p.y, r }));
    if (accept.has(s)) g.append(sv("circle", { class: "c", cx: p.x, cy: p.y, r: r - 5, style: "fill:none" }));
    g.append(sv("text", { x: p.x, y: p.y, style: s.length > 9 ? "font-size:11px" : "" }, s));
    if (m.labels && m.labels[s]) g.append(sv("title", null, m.labels[s]));
    if (s === m.start) g.append(sv("path", { d: "M" + (p.x - r - 38) + "," + p.y + " L" + (p.x - r - 2) + "," + p.y, stroke: "#445", "stroke-width": 1.8, fill: "none", "marker-end": mid }));
    ng.append(g);
    nodeEls[s] = g;
  });
  svg.append(ng);
  svg.setActive = list => {
    const set = new Set(list || []);
    for (const s in nodeEls) nodeEls[s].classList.toggle("active", set.has(s));
  };
  const wrap = h("div", { class: "svgwrap" }, svg);
  wrap.setActive = svg.setActive;
  if (opts.active) svg.setActive(opts.active);
  return wrap;
}

function tableView(m) {
  const head = h("tr", null, h("th", null, "δ"), m.symbols.map(s => h("th", null, s === "other" ? "other" : s)));
  const rows = m.rows.map(r => h("tr", null,
    h("td", null, (r.start ? "→ " : "") + (r.accept ? "* " : "") + r.state),
    r.cells.map(c => h("td", null, c))));
  return h("div", { class: "tw" }, h("table", null, head, rows));
}

function formalView(m) {
  return h("div", { class: "formal" }, m.formal.join("\n") + "\n(→ start state,  * accept state)");
}

function machineBlock(m, title, opts) {
  const kids = [];
  if (title) kids.push(h("h3", null, title, " ", h("span", { class: "pill" }, m.kind), h("span", { class: "pill" }, m.states.length + " states")));
  const d = drawAutomaton(m, opts);
  kids.push(d);
  kids.push(h("details", null, h("summary", null, "Transition table and formal description"), tableView(m), formalView(m)));
  const box = h("div", null, kids);
  box.diagram = d;
  return box;
}

function resultsTable(list) {
  return h("div", { class: "tw" }, h("table", null,
    h("tr", null, h("th", null, "String"), h("th", null, "Result")),
    list.map(r => h("tr", null, h("td", null, r.input),
      h("td", { class: r.error ? "no" : (r.accepted ? "ok" : "no") }, r.error ? "Rejected (" + r.error + ")" : (r.accepted ? "Accepted" : "Rejected"))))));
}

function kvTable(obj, skip) {
  skip = skip || [];
  const rows = [];
  for (const k in obj) {
    if (skip.includes(k)) continue;
    rows.push(h("tr", null, h("td", null, k), h("td", null, renderValue(obj[k]))));
  }
  return h("table", { class: "kv" }, rows);
}

function renderValue(v) {
  if (v === null || v === undefined) return "—";
  if (typeof v === "boolean") return h("span", { class: "bool " + (v ? "t" : "f") }, v ? "Yes" : "No");
  if (Array.isArray(v)) {
    if (v.length && typeof v[0] === "object") return h("div", { class: "tw" }, kvRows(v));
    return h("div", { class: "list" }, v.map(x => h("span", null, String(x))));
  }
  if (typeof v === "object") return kvTable(v);
  return String(v);
}

function kvRows(arr) {
  const keys = Object.keys(arr[0]);
  return h("table", null, h("tr", null, keys.map(k => h("th", null, k))),
    arr.map(r => h("tr", null, keys.map(k => h("td", null, renderValue(r[k]))))));
}

function treeView(node) {
  const li = n => {
    const lab = (n.via ? (n.via === "ε" ? "—ε→ " : "—" + n.via + "→ ") : "") + n.state;
    const tag = { accept: " ✓ accept", reject: " ✗ reject", dead: " ✗ dies", open: "" }[n.status];
    const el = h("li", null, h("span", { class: n.status }, lab + tag));
    if (n.children.length) el.append(h("ul", null, n.children.map(li)));
    return el;
  };
  return h("div", { class: "tree" }, h("ul", null, li(node)));
}
