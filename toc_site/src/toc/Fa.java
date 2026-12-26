package toc;

import java.util.*;
import java.util.stream.Collectors;

public final class Fa {
    public static final String EPS = "ε";
    public static final String OTHER = "other";

    public final List<String> states = new ArrayList<>();
    public final List<String> alphabet = new ArrayList<>();
    public boolean other;
    public String start;
    public final Set<String> accept = new LinkedHashSet<>();
    public final Map<String, Map<String, Set<String>>> delta = new HashMap<>();
    public final Map<String, String> labels = new HashMap<>();

    public void addState(String s) {
        if (!states.contains(s)) states.add(s);
    }

    public void addSymbol(String a) {
        if (a.equals(EPS)) return;
        if (a.equals(OTHER)) {
            other = true;
            return;
        }
        if (!alphabet.contains(a)) alphabet.add(a);
    }

    public void add(String from, String sym, String to) {
        addState(from);
        addState(to);
        addSymbol(sym);
        delta.computeIfAbsent(from, k -> new HashMap<>()).computeIfAbsent(sym, k -> new LinkedHashSet<>()).add(to);
    }

    public Set<String> targets(String s, String sym) {
        Map<String, Set<String>> m = delta.get(s);
        if (m == null) return Collections.emptySet();
        Set<String> t = m.get(sym);
        return t == null ? Collections.emptySet() : t;
    }

    public List<String> symbols() {
        List<String> l = new ArrayList<>(alphabet);
        if (other) l.add(OTHER);
        return l;
    }

    public boolean hasEps() {
        for (Map<String, Set<String>> m : delta.values()) {
            Set<String> e = m.get(EPS);
            if (e != null && !e.isEmpty()) return true;
        }
        return false;
    }

    public boolean deterministic() {
        if (hasEps()) return false;
        for (String s : states) for (String a : symbols()) if (targets(s, a).size() > 1) return false;
        return true;
    }

    public boolean complete() {
        for (String s : states) for (String a : symbols()) if (targets(s, a).size() != 1) return false;
        return true;
    }

    public String kind() {
        if (deterministic()) return complete() ? "DFA" : "DFA (partial)";
        return "NFA";
    }

    public Set<String> closure(Collection<String> seed) {
        Set<String> out = new LinkedHashSet<>(seed);
        Deque<String> q = new ArrayDeque<>(seed);
        while (!q.isEmpty()) {
            String s = q.poll();
            for (String t : targets(s, EPS)) if (out.add(t)) q.add(t);
        }
        return out;
    }

    public List<String> ordered(Collection<String> set) {
        List<String> l = new ArrayList<>(set);
        l.sort(Comparator.comparingInt(states::indexOf));
        return l;
    }

    public Fa copy() {
        Fa c = new Fa();
        c.absorb(this);
        c.start = start;
        c.accept.addAll(accept);
        return c;
    }

    public void absorb(Fa x) {
        for (String s : x.states) addState(s);
        for (String a : x.alphabet) addSymbol(a);
        if (x.other) other = true;
        for (Map.Entry<String, Map<String, Set<String>>> e : x.delta.entrySet())
            for (Map.Entry<String, Set<String>> f : e.getValue().entrySet())
                for (String t : f.getValue()) add(e.getKey(), f.getKey(), t);
        labels.putAll(x.labels);
    }

    public Fa renamed(String prefix) {
        Fa c = new Fa();
        for (String s : states) c.addState(prefix + s);
        for (String a : alphabet) c.addSymbol(a);
        c.other = other;
        for (Map.Entry<String, Map<String, Set<String>>> e : delta.entrySet())
            for (Map.Entry<String, Set<String>> f : e.getValue().entrySet())
                for (String t : f.getValue()) c.add(prefix + e.getKey(), f.getKey(), prefix + t);
        c.start = prefix + start;
        for (String a : accept) c.accept.add(prefix + a);
        for (Map.Entry<String, String> l : labels.entrySet()) c.labels.put(prefix + l.getKey(), l.getValue());
        return c;
    }

    public static String fresh(String base, Collection<String> used) {
        String n = base;
        while (used.contains(n)) n += "'";
        return n;
    }

    public String symbolFor(String tok) {
        if (alphabet.contains(tok)) return tok;
        if (other) return OTHER;
        return null;
    }

    public List<String> tokenize(String input) {
        String t = input == null ? "" : input.trim();
        List<String> out = new ArrayList<>();
        if (t.isEmpty() || t.equals(EPS)) return out;
        boolean multi = alphabet.stream().anyMatch(a -> a.codePointCount(0, a.length()) > 1);
        if (multi) {
            for (String p : t.split("[\\s,]+")) if (!p.isEmpty()) out.add(p);
        } else {
            t.codePoints().forEach(cp -> out.add(new String(Character.toChars(cp))));
        }
        return out;
    }

    public Map<String, Object> run(String input) {
        List<String> toks = tokenize(input);
        List<Object> steps = new ArrayList<>();
        Set<String> cur = closure(start == null ? List.of() : List.of(start));
        steps.add(Json.obj("read", null, "sym", null, "active", ordered(cur)));
        String error = null;
        List<String> syms = new ArrayList<>();
        for (String tok : toks) {
            String sym = symbolFor(tok);
            if (sym == null) {
                error = "'" + tok + "' is not in the alphabet";
                break;
            }
            syms.add(sym);
            Set<String> next = new LinkedHashSet<>();
            for (String s : cur) next.addAll(targets(s, sym));
            cur = closure(next);
            steps.add(Json.obj("read", tok, "sym", sym, "active", ordered(cur)));
        }
        boolean acc = error == null && cur.stream().anyMatch(accept::contains);
        Map<String, Object> out = Json.obj("kind", kind(), "tokens", toks, "steps", steps, "accepted", acc, "error", error);
        if (!deterministic() && error == null) {
            budget = 700;
            out.put("tree", node(start, 0, null, syms, new HashSet<>()));
            out.put("truncated", budget <= 0);
        }
        return out;
    }

    private int budget;

    private Map<String, Object> node(String state, int pos, String via, List<String> syms, Set<String> epsPath) {
        budget--;
        Set<String> path = new HashSet<>(epsPath);
        path.add(state);
        List<Object> kids = new ArrayList<>();
        if (budget > 0) {
            for (String t : ordered(targets(state, EPS))) if (!path.contains(t)) kids.add(node(t, pos, EPS, syms, path));
            if (pos < syms.size())
                for (String t : ordered(targets(state, syms.get(pos)))) kids.add(node(t, pos + 1, syms.get(pos), syms, new HashSet<>()));
        }
        boolean atEnd = pos == syms.size();
        String status;
        if (atEnd && accept.contains(state)) status = "accept";
        else if (!kids.isEmpty()) status = "open";
        else status = atEnd ? "reject" : "dead";
        return Json.obj("state", state, "pos", pos, "via", via, "status", status, "children", kids);
    }

    public static String subsetName(Fa f, Collection<String> set) {
        if (set.isEmpty()) return "∅";
        return "{" + String.join(",", f.ordered(set)) + "}";
    }

    public static final class Det {
        public Fa dfa;
        public List<Object> rows = new ArrayList<>();
        public String startName;
    }

    public Det determinize(boolean full) {
        if (start == null) throw new IllegalArgumentException("Machine has no start state");
        List<String> syms = symbols();
        Det det = new Det();
        Fa d = new Fa();
        d.alphabet.addAll(alphabet);
        d.other = other;
        det.dfa = d;
        Set<String> s0 = closure(List.of(start));
        det.startName = subsetName(this, s0);
        d.start = det.startName;
        if (full) {
            int k = states.size();
            if (k > 10) throw new IllegalArgumentException("Full 2^k construction is limited to 10 states");
            List<Integer> masks = new ArrayList<>();
            for (int m = 0; m < (1 << k); m++) masks.add(m);
            masks.sort((x, y) -> {
                int c = Integer.compare(Integer.bitCount(x), Integer.bitCount(y));
                if (c != 0) return c;
                for (int b = 0; b < k; b++) {
                    int bx = (x >> b) & 1, by = (y >> b) & 1;
                    if (bx != by) return by - bx;
                }
                return 0;
            });
            for (int m : masks) {
                Set<String> set = new LinkedHashSet<>();
                for (int b = 0; b < k; b++) if ((m >> b & 1) == 1) set.add(states.get(b));
                d.addState(subsetName(this, set));
            }
            for (int m : masks) {
                Set<String> set = new LinkedHashSet<>();
                for (int b = 0; b < k; b++) if ((m >> b & 1) == 1) set.add(states.get(b));
                row(det, d, set, syms);
            }
        } else {
            Map<String, Set<String>> seen = new LinkedHashMap<>();
            Deque<Set<String>> q = new ArrayDeque<>();
            seen.put(det.startName, s0);
            q.add(s0);
            d.addState(det.startName);
            while (!q.isEmpty()) {
                Set<String> r = q.poll();
                row(det, d, r, syms);
                for (String a : syms) {
                    Set<String> nx = nextSet(r, a);
                    String nn = subsetName(this, nx);
                    if (!seen.containsKey(nn)) {
                        seen.put(nn, nx);
                        q.add(nx);
                        d.addState(nn);
                    }
                }
            }
        }
        return det;
    }

    private Set<String> nextSet(Set<String> r, String a) {
        Set<String> nx = new LinkedHashSet<>();
        for (String x : r) nx.addAll(targets(x, a));
        return closure(nx);
    }

    private void row(Det det, Fa d, Set<String> r, List<String> syms) {
        String rn = subsetName(this, r);
        boolean acc = r.stream().anyMatch(accept::contains);
        if (acc) d.accept.add(rn);
        Map<String, Object> cells = new LinkedHashMap<>();
        for (String a : syms) {
            String nn = subsetName(this, nextSet(r, a));
            d.add(rn, a, nn);
            cells.put(a, nn);
        }
        det.rows.add(Json.obj("subset", rn, "accept", acc, "start", rn.equals(det.startName), "cells", cells));
    }

    public Fa completedOver(List<String> sigma, boolean oth) {
        Fa c = copy();
        for (String a : sigma) c.addSymbol(a);
        if (oth) c.other = true;
        List<String> syms = c.symbols();
        boolean missing = false;
        for (String s : c.states) for (String a : syms) if (c.targets(s, a).isEmpty()) missing = true;
        if (missing) {
            String dead = fresh("qd", c.states);
            c.addState(dead);
            for (String s : new ArrayList<>(c.states)) for (String a : syms) if (c.targets(s, a).isEmpty()) c.add(s, a, dead);
        }
        return c;
    }

    public Fa completeDfaOver(List<String> sigma, boolean oth) {
        if (deterministic()) return completedOver(sigma, oth);
        Fa c = copy();
        for (String a : sigma) c.addSymbol(a);
        if (oth) c.other = true;
        return c.determinize(false).dfa;
    }

    public Fa reachableOnly() {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> q = new ArrayDeque<>();
        seen.add(start);
        q.add(start);
        while (!q.isEmpty()) {
            String s = q.poll();
            for (String a : symbols()) for (String t : targets(s, a)) if (seen.add(t)) q.add(t);
        }
        Fa r = new Fa();
        for (String s : states) if (seen.contains(s)) r.addState(s);
        r.alphabet.addAll(alphabet);
        r.other = other;
        for (String s : r.states) for (String a : symbols()) for (String t : targets(s, a)) r.add(s, a, t);
        r.start = start;
        for (String a : accept) if (seen.contains(a)) r.accept.add(a);
        for (String s : r.states) if (labels.containsKey(s)) r.labels.put(s, labels.get(s));
        return r;
    }

    public Fa minimized() {
        Fa d = deterministic() ? copy() : determinize(false).dfa;
        d = d.completedOver(d.alphabet, d.other).reachableOnly();
        List<String> syms = d.symbols();
        Map<String, Integer> block = new HashMap<>();
        for (String s : d.states) block.put(s, d.accept.contains(s) ? 1 : 0);
        int count = new HashSet<>(block.values()).size();
        while (true) {
            Map<String, Integer> sigIds = new LinkedHashMap<>();
            Map<String, Integer> nb = new HashMap<>();
            for (String s : d.states) {
                StringBuilder sig = new StringBuilder().append(block.get(s));
                for (String a : syms) sig.append('|').append(block.get(d.targets(s, a).iterator().next()));
                nb.put(s, sigIds.computeIfAbsent(sig.toString(), k -> sigIds.size()));
            }
            block = nb;
            if (sigIds.size() == count) break;
            count = sigIds.size();
        }
        Map<Integer, List<String>> members = new LinkedHashMap<>();
        for (String s : d.states) members.computeIfAbsent(block.get(s), k -> new ArrayList<>()).add(s);
        Map<Integer, String> names = new LinkedHashMap<>();
        Deque<Integer> q = new ArrayDeque<>();
        int sb = block.get(d.start);
        names.put(sb, "m0");
        q.add(sb);
        while (!q.isEmpty()) {
            int b = q.poll();
            String rep = members.get(b).get(0);
            for (String a : syms) {
                int tb = block.get(d.targets(rep, a).iterator().next());
                if (!names.containsKey(tb)) {
                    names.put(tb, "m" + names.size());
                    q.add(tb);
                }
            }
        }
        Fa m = new Fa();
        m.alphabet.addAll(d.alphabet);
        m.other = d.other;
        List<Map.Entry<Integer, String>> ord = new ArrayList<>(names.entrySet());
        ord.sort(Comparator.comparingInt(e -> Integer.parseInt(e.getValue().substring(1))));
        for (Map.Entry<Integer, String> e : ord) m.addState(e.getValue());
        for (Map.Entry<Integer, String> e : ord) {
            String rep = members.get(e.getKey()).get(0);
            for (String a : syms) m.add(e.getValue(), a, names.get(block.get(d.targets(rep, a).iterator().next())));
            if (d.accept.contains(rep)) m.accept.add(e.getValue());
            m.labels.put(e.getValue(), String.join("≡", members.get(e.getKey())));
        }
        m.start = "m0";
        return m;
    }

    public static Fa product(Fa a0, Fa b0, boolean union, boolean full) {
        List<String> sigma = new ArrayList<>(a0.alphabet);
        for (String s : b0.alphabet) if (!sigma.contains(s)) sigma.add(s);
        boolean oth = a0.other || b0.other;
        Fa a = a0.completeDfaOver(sigma, oth), b = b0.completeDfaOver(sigma, oth);
        Fa p = new Fa();
        p.alphabet.addAll(sigma);
        p.other = oth;
        List<String> syms = p.symbols();
        String s0 = "(" + a.start + "," + b.start + ")";
        Set<String> keep = new LinkedHashSet<>();
        if (full) {
            for (String x : a.states) for (String y : b.states) keep.add("(" + x + "," + y + ")");
        } else {
            Deque<String[]> q = new ArrayDeque<>();
            q.add(new String[]{a.start, b.start});
            keep.add(s0);
            while (!q.isEmpty()) {
                String[] pr = q.poll();
                for (String sy : syms) {
                    String nx = a.targets(pr[0], sy).iterator().next(), ny = b.targets(pr[1], sy).iterator().next();
                    String nm = "(" + nx + "," + ny + ")";
                    if (keep.add(nm)) q.add(new String[]{nx, ny});
                }
            }
        }
        for (String x : a.states)
            for (String y : b.states) {
                String nm = "(" + x + "," + y + ")";
                if (!keep.contains(nm)) continue;
                p.addState(nm);
                for (String sy : syms)
                    p.add(nm, sy, "(" + a.targets(x, sy).iterator().next() + "," + b.targets(y, sy).iterator().next() + ")");
                boolean ax = a.accept.contains(x), by = b.accept.contains(y);
                if (union ? (ax || by) : (ax && by)) p.accept.add(nm);
            }
        p.start = s0;
        return p;
    }

    public static Fa unionNfa(Fa a0, Fa b0) {
        Fa a = a0.renamed("A."), b = b0.renamed("B.");
        Fa n = new Fa();
        n.absorb(a);
        n.absorb(b);
        String s = fresh("s", n.states);
        n.addState(s);
        n.start = s;
        n.add(s, EPS, a.start);
        n.add(s, EPS, b.start);
        n.accept.addAll(a.accept);
        n.accept.addAll(b.accept);
        return n;
    }

    public static Fa concatNfa(Fa a0, Fa b0) {
        Fa a = a0.renamed("A."), b = b0.renamed("B.");
        Fa n = new Fa();
        n.absorb(a);
        n.absorb(b);
        n.start = a.start;
        for (String f : a.accept) n.add(f, EPS, b.start);
        n.accept.addAll(b.accept);
        return n;
    }

    public static Fa starNfa(Fa a0) {
        Fa n = a0.copy();
        String s = fresh("s", n.states);
        n.addState(s);
        n.add(s, EPS, a0.start);
        for (String f : a0.accept) n.add(f, EPS, a0.start);
        n.accept.add(s);
        n.start = s;
        return n;
    }

    public static String counterexample(Fa a, Fa b) {
        List<String> sigma = new ArrayList<>(a.alphabet);
        for (String s : b.alphabet) if (!sigma.contains(s)) sigma.add(s);
        boolean oth = a.other || b.other;
        Fa da = a.completeDfaOver(sigma, oth), db = b.completeDfaOver(sigma, oth);
        List<String> syms = da.symbols();
        Map<String, String[]> parent = new HashMap<>();
        Deque<String[]> q = new ArrayDeque<>();
        String k0 = da.start + "\u0000" + db.start;
        parent.put(k0, null);
        q.add(new String[]{da.start, db.start, ""});
        while (!q.isEmpty()) {
            String[] cur = q.poll();
            if (da.accept.contains(cur[0]) != db.accept.contains(cur[1])) {
                String w = cur[2];
                return w.isEmpty() ? "ε" : w.replace("\u0001", "").trim().isEmpty() ? w : w;
            }
            for (String sy : syms) {
                String nx = da.targets(cur[0], sy).iterator().next(), ny = db.targets(cur[1], sy).iterator().next();
                String key = nx + "\u0000" + ny;
                if (parent.containsKey(key)) continue;
                parent.put(key, cur);
                String piece = sy.equals(OTHER) ? "·" : sy;
                boolean multi = sigma.stream().anyMatch(x -> x.length() > 1);
                q.add(new String[]{nx, ny, cur[2] + (multi && !cur[2].isEmpty() ? " " : "") + piece});
            }
        }
        return null;
    }

    public List<String> enumerate(int maxLen, int maxCount) {
        Fa d = completeDfaOver(alphabet, other);
        List<String> syms = new ArrayList<>(d.alphabet);
        Set<String> live = new HashSet<>(d.accept);
        boolean ch = true;
        while (ch) {
            ch = false;
            for (String s : d.states) {
                if (live.contains(s)) continue;
                for (String a : d.symbols()) {
                    String t = d.targets(s, a).iterator().next();
                    if (live.contains(t)) {
                        live.add(s);
                        ch = true;
                        break;
                    }
                }
            }
        }
        boolean multi = syms.stream().anyMatch(x -> x.length() > 1);
        List<String> out = new ArrayList<>();
        Deque<String[]> q = new ArrayDeque<>();
        q.add(new String[]{d.start, "", "0"});
        while (!q.isEmpty() && out.size() < maxCount) {
            String[] cur = q.poll();
            if (d.accept.contains(cur[0])) out.add(cur[1].isEmpty() ? "ε" : cur[1]);
            int len = Integer.parseInt(cur[2]);
            if (len >= maxLen) continue;
            for (String a : syms) {
                String t = d.targets(cur[0], a).iterator().next();
                if (!live.contains(t)) continue;
                q.add(new String[]{t, cur[1] + (multi && !cur[1].isEmpty() ? " " : "") + a, String.valueOf(len + 1)});
            }
        }
        return out;
    }

    public static Fa parse(String text) {
        Fa f = new Fa();
        List<String> declared = new ArrayList<>();
        List<String> declAlpha = new ArrayList<>();
        int ln = 0;
        for (String raw : text.split("\\R")) {
            ln++;
            String line = raw;
            int h = line.indexOf('#');
            if (h >= 0) line = line.substring(0, h);
            line = line.trim();
            if (line.isEmpty()) continue;
            String low = line.toLowerCase();
            if (low.matches("^(start|initial)\\s*[:=].*")) {
                f.start = line.substring(line.indexOf(low.contains(":") && (low.indexOf(':') < low.indexOf('=') || !low.contains("=")) ? ':' : '=') + 1).trim();
                f.addState(f.start);
                continue;
            }
            if (low.matches("^(accept|final|f)\\s*[:=].*")) {
                int c = line.indexOf(':') >= 0 ? line.indexOf(':') : line.indexOf('=');
                String v = line.substring(c + 1).trim();
                if (!v.isEmpty() && !v.equals("-") && !v.equalsIgnoreCase("none") && !v.equals("∅"))
                    for (String p : v.split("[,\\s]+")) if (!p.isEmpty()) f.accept.add(p);
                continue;
            }
            if (low.matches("^(states|q)\\s*[:=].*")) {
                int c = line.indexOf(':') >= 0 ? line.indexOf(':') : line.indexOf('=');
                for (String p : line.substring(c + 1).trim().split("[,\\s]+")) if (!p.isEmpty()) declared.add(p);
                continue;
            }
            if (low.matches("^(alphabet|sigma|σ)\\s*[:=].*")) {
                int c = line.indexOf(':') >= 0 ? line.indexOf(':') : line.indexOf('=');
                for (String p : line.substring(c + 1).trim().split("[,\\s]+")) if (!p.isEmpty()) declAlpha.add(p);
                continue;
            }
            if (low.matches("^other\\s*[:=].*")) {
                String v = line.substring(line.indexOf(low.indexOf(':') >= 0 ? ':' : '=') + 1).trim().toLowerCase();
                f.other = v.equals("yes") || v.equals("true") || v.equals("1");
                continue;
            }
            String[] parts = line.split("\\s+");
            if (parts.length != 3)
                throw new IllegalArgumentException("Line " + ln + ": expected 'from symbol[,symbol] to[,to]' but got '" + line + "'");
            for (String sy : parts[1].split(",")) {
                if (sy.isEmpty()) continue;
                for (String to : parts[2].split(",")) if (!to.isEmpty()) f.add(parts[0], sy, to);
            }
        }
        for (String s : declared) f.addState(s);
        for (String a : declAlpha) f.addSymbol(a);
        if (f.start == null) {
            if (f.states.isEmpty()) throw new IllegalArgumentException("Machine is empty");
            throw new IllegalArgumentException("Missing 'start: <state>' line");
        }
        for (String a : f.accept) f.addState(a);
        if (!declared.isEmpty()) {
            List<String> ord = new ArrayList<>(declared);
            for (String s : f.states) if (!ord.contains(s)) ord.add(s);
            f.states.clear();
            f.states.addAll(ord);
        } else {
            f.states.remove(f.start);
            f.states.add(0, f.start);
        }
        return f;
    }

    public String toText() {
        StringBuilder sb = new StringBuilder();
        sb.append("start: ").append(start).append('\n');
        sb.append("accept: ").append(accept.isEmpty() ? "-" : String.join(", ", ordered(accept))).append('\n');
        if (other) sb.append("other: yes\n");
        List<String> all = new ArrayList<>(symbols());
        if (hasEps()) all.add(EPS);
        for (String s : states) {
            Map<String, List<String>> byTarget = new LinkedHashMap<>();
            for (String a : all) for (String t : ordered(targets(s, a))) byTarget.computeIfAbsent(t, k -> new ArrayList<>()).add(a);
            for (Map.Entry<String, List<String>> e : byTarget.entrySet())
                sb.append(s).append(' ').append(String.join(",", e.getValue())).append(' ').append(e.getKey()).append('\n');
        }
        return sb.toString();
    }

    public Map<String, Object> toJson() {
        List<String> all = new ArrayList<>(symbols());
        boolean eps = hasEps();
        if (eps) all.add(EPS);
        List<Object> edges = new ArrayList<>();
        List<Object> rows = new ArrayList<>();
        for (String s : states) {
            Map<String, List<String>> byTarget = new LinkedHashMap<>();
            List<Object> cells = new ArrayList<>();
            for (String a : all) {
                List<String> t = ordered(targets(s, a));
                cells.add(t.isEmpty() ? "∅" : String.join(",", t));
                for (String x : t) byTarget.computeIfAbsent(x, k -> new ArrayList<>()).add(a);
            }
            for (Map.Entry<String, List<String>> e : byTarget.entrySet())
                edges.add(Json.obj("from", s, "to", e.getKey(), "label", String.join(",", e.getValue())));
            rows.add(Json.obj("state", s, "start", s.equals(start), "accept", accept.contains(s), "cells", cells));
        }
        List<String> formal = new ArrayList<>();
        formal.add("Q = {" + String.join(", ", states) + "}");
        formal.add("Σ = {" + String.join(", ", alphabet) + "}" + (other ? " ∪ {any other key}" : ""));
        formal.add("q0 = " + start);
        formal.add("F = " + (accept.isEmpty() ? "∅" : "{" + String.join(", ", ordered(accept)) + "}"));
        return Json.obj(
                "text", toText(),
                "kind", kind(),
                "states", states,
                "alphabet", symbols(),
                "other", other,
                "start", start,
                "accept", ordered(accept),
                "edges", edges,
                "labels", labels,
                "symbols", all,
                "rows", rows,
                "formal", formal);
    }

    @Override
    public String toString() {
        return toText() + states.stream().collect(Collectors.joining(","));
    }
}
