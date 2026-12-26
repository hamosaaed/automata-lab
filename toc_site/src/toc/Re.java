package toc;

import java.util.*;

public final class Re {
    public static final char EPS = 'e', EMPTY = '0', SYM = 's', UNION = 'u', CAT = 'c', STAR = '*', PLUS = '+', OPT = '?';

    public final char type;
    public final String sym;
    public final Re a, b;

    private Re(char type, String sym, Re a, Re b) {
        this.type = type;
        this.sym = sym;
        this.a = a;
        this.b = b;
    }

    public static final Re EPSILON = new Re(EPS, null, null, null);
    public static final Re NOTHING = new Re(EMPTY, null, null, null);

    public static Re sym(String s) { return new Re(SYM, s, null, null); }
    public static Re rawUnion(Re x, Re y) { return new Re(UNION, null, x, y); }
    public static Re rawCat(Re x, Re y) { return new Re(CAT, null, x, y); }
    public static Re rawStar(Re x) { return new Re(STAR, null, x, null); }
    public static Re rawPlus(Re x) { return new Re(PLUS, null, x, null); }
    public static Re rawOpt(Re x) { return new Re(OPT, null, x, null); }

    public static Re union(Re x, Re y) {
        if (x.type == EMPTY) return y;
        if (y.type == EMPTY) return x;
        if (x.equals(y)) return x;
        return rawUnion(x, y);
    }

    public static Re cat(Re x, Re y) {
        if (x.type == EMPTY || y.type == EMPTY) return NOTHING;
        if (x.type == EPS) return y;
        if (y.type == EPS) return x;
        return rawCat(x, y);
    }

    public static Re star(Re x) {
        if (x.type == EPS || x.type == EMPTY) return EPSILON;
        if (x.type == STAR) return x;
        return rawStar(x);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Re)) return false;
        Re r = (Re) o;
        return type == r.type && Objects.equals(sym, r.sym) && Objects.equals(a, r.a) && Objects.equals(b, r.b);
    }

    @Override
    public int hashCode() { return Objects.hash(type, sym, a, b); }

    private int prec() {
        switch (type) {
            case UNION: return 0;
            case CAT: return 1;
            default: return 2;
        }
    }

    private static String symText(String s) {
        return "+*?|∪()[]\\ε∅".contains(s) ? "\\" + s : s;
    }

    @Override
    public String toString() {
        switch (type) {
            case EPS: return "ε";
            case EMPTY: return "∅";
            case SYM: return symText(sym);
            case UNION: return a.str(0) + " ∪ " + b.str(0);
            case CAT: return a.str(1) + b.str(1);
            case STAR: return a.str(3) + "*";
            case PLUS: return a.str(3) + "⁺";
            default: return a.str(3) + "?";
        }
    }

    private String str(int ctx) {
        String s = toString();
        boolean paren;
        if (ctx == 3) paren = type == UNION || type == CAT || type == STAR || type == PLUS || type == OPT;
        else paren = prec() < ctx;
        if (ctx == 3 && type == SYM) paren = false;
        if (ctx == 3 && (type == EPS || type == EMPTY)) paren = false;
        return paren ? "(" + s + ")" : s;
    }

    public Set<String> symbols() {
        Set<String> out = new LinkedHashSet<>();
        collect(out);
        return out;
    }

    private void collect(Set<String> out) {
        if (type == SYM) out.add(sym);
        if (a != null) a.collect(out);
        if (b != null) b.collect(out);
    }

    public static Re parse(String text) {
        Parser p = new Parser(text);
        Re r = p.union();
        p.skip();
        if (p.i < p.s.length) throw new IllegalArgumentException("Unexpected '" + new String(Character.toChars(p.s[p.i])) + "' at position " + (p.i + 1));
        return r;
    }

    private static final class Parser {
        final int[] s;
        int i;

        Parser(String t) { s = t.codePoints().toArray(); }

        void skip() { while (i < s.length && Character.isWhitespace(s[i])) i++; }

        boolean peekIs(int c) { skip(); return i < s.length && s[i] == c; }

        Re union() {
            Re r = cat();
            while (peekIs('|') || peekIs('∪')) {
                i++;
                r = rawUnion(r, cat());
            }
            return r;
        }

        boolean atomStart() {
            skip();
            if (i >= s.length) return false;
            int c = s[i];
            return c != '|' && c != '∪' && c != ')';
        }

        Re cat() {
            if (!atomStart()) return EPSILON;
            Re r = postfix();
            while (atomStart()) r = rawCat(r, postfix());
            return r;
        }

        Re postfix() {
            Re r = atom();
            while (true) {
                skip();
                if (i >= s.length) break;
                int c = s[i];
                if (c == '*') r = rawStar(r);
                else if (c == '+' || c == '⁺') r = rawPlus(r);
                else if (c == '?') r = rawOpt(r);
                else break;
                i++;
            }
            return r;
        }

        String ch(int c) { return new String(Character.toChars(c)); }

        Re atom() {
            skip();
            int c = s[i];
            if (c == '(') {
                i++;
                Re r = union();
                if (!peekIs(')')) throw new IllegalArgumentException("Missing ')'");
                i++;
                return r;
            }
            if (c == 'ε') { i++; return EPSILON; }
            if (c == '∅') { i++; return NOTHING; }
            if (c == '\\') {
                if (i + 1 >= s.length) throw new IllegalArgumentException("Dangling '\\'");
                i += 2;
                return sym(ch(s[i - 1]));
            }
            if (c == '[') {
                i++;
                Re r = null;
                while (i < s.length && s[i] != ']') {
                    int lo = s[i];
                    if (lo == '\\' && i + 1 < s.length) { i++; lo = s[i]; }
                    i++;
                    int hi = lo;
                    if (i + 1 < s.length && s[i] == '-' && s[i + 1] != ']') {
                        hi = s[i + 1];
                        i += 2;
                    }
                    if (hi < lo) throw new IllegalArgumentException("Bad range in [...]");
                    for (int x = lo; x <= hi; x++) {
                        Re t = sym(ch(x));
                        r = r == null ? t : rawUnion(r, t);
                    }
                }
                if (i >= s.length) throw new IllegalArgumentException("Missing ']'");
                i++;
                return r == null ? NOTHING : r;
            }
            i++;
            return sym(ch(c));
        }
    }

    private static final class Builder {
        final List<Object> stages = new ArrayList<>();
        final boolean record;

        Builder(boolean record) { this.record = record; }

        Fa build(Re n) {
            Fa f;
            switch (n.type) {
                case EPS: {
                    f = new Fa();
                    f.addState("s");
                    f.start = "s";
                    f.accept.add("s");
                    break;
                }
                case EMPTY: {
                    f = new Fa();
                    f.addState("s");
                    f.start = "s";
                    break;
                }
                case SYM: {
                    f = new Fa();
                    f.add("s", n.sym, "f");
                    f.start = "s";
                    f.accept.add("f");
                    break;
                }
                case UNION: f = Fa.unionNfa(build(n.a), build(n.b)); break;
                case CAT: f = Fa.concatNfa(build(n.a), build(n.b)); break;
                case STAR: f = Fa.starNfa(build(n.a)); break;
                case PLUS: {
                    Fa x = build(n.a);
                    f = Fa.concatNfa(x, Fa.starNfa(x));
                    break;
                }
                default: {
                    Fa x = build(n.a);
                    Fa e = new Fa();
                    e.addState("s");
                    e.start = "s";
                    e.accept.add("s");
                    f = Fa.unionNfa(x, e);
                }
            }
            if (record && n.type != SYM && n.type != EPS && n.type != EMPTY) {
                Fa r = renumber(f);
                stages.add(Json.obj("expr", n.toString(), "op", opName(n.type), "states", r.states.size(), "nfa", r.toJson()));
            }
            return f;
        }
    }

    static String opName(char t) {
        switch (t) {
            case UNION: return "union";
            case CAT: return "concatenation";
            case STAR: return "star";
            case PLUS: return "plus (R·R*)";
            default: return "optional (R ∪ ε)";
        }
    }

    public static Fa renumber(Fa f) {
        Map<String, String> m = new LinkedHashMap<>();
        Deque<String> q = new ArrayDeque<>();
        m.put(f.start, "q1");
        q.add(f.start);
        List<String> syms = new ArrayList<>(f.symbols());
        syms.add(Fa.EPS);
        while (!q.isEmpty()) {
            String s = q.poll();
            for (String a : syms) for (String t : f.ordered(f.targets(s, a))) if (!m.containsKey(t)) {
                m.put(t, "q" + (m.size() + 1));
                q.add(t);
            }
        }
        for (String s : f.states) if (!m.containsKey(s)) m.put(s, "q" + (m.size() + 1));
        Fa r = new Fa();
        List<String> ord = new ArrayList<>(m.keySet());
        ord.sort(Comparator.comparingInt(k -> Integer.parseInt(m.get(k).substring(1))));
        for (String s : ord) r.addState(m.get(s));
        for (String a : f.alphabet) r.addSymbol(a);
        r.other = f.other;
        for (String s : f.states) for (String a : syms) for (String t : f.targets(s, a)) r.add(m.get(s), a, m.get(t));
        r.start = m.get(f.start);
        for (String a : f.accept) r.accept.add(m.get(a));
        return r;
    }

    public Fa toNfa() { return renumber(new Builder(false).build(this)); }

    public Map<String, Object> stages() {
        Builder b = new Builder(true);
        Fa f = renumber(b.build(this));
        return Json.obj("stages", b.stages, "nfa", f);
    }

    public Fa toNfaWithStages(List<Object> out) {
        Builder b = new Builder(true);
        Fa f = renumber(b.build(this));
        out.addAll(b.stages);
        return f;
    }

    public boolean matches(String input) {
        Fa f = toNfa();
        return (Boolean) f.run(input).get("accepted");
    }
}
