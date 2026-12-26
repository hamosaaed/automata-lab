package toc;

import java.util.*;
import java.util.function.Function;

public final class Logic {
    private Logic() {}

    interface Node { boolean eval(Map<String, Boolean> env); }

    private static final class P {
        final String s;
        int i;
        final Set<String> vars = new TreeSet<>();

        P(String s) { this.s = s; }

        void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

        boolean eat(String... toks) {
            ws();
            for (String t : toks) if (s.startsWith(t, i)) { i += t.length(); return true; }
            return false;
        }

        Node iff() {
            Node l = imp();
            while (true) {
                int save = i;
                if (eat("<->", "↔", "<=>")) { Node a = l, b = imp(); l = e -> a.eval(e) == b.eval(e); }
                else { i = save; return l; }
            }
        }

        Node imp() {
            Node l = or();
            int save = i;
            if (eat("->", "→", "=>")) { Node a = l, b = imp(); return e -> !a.eval(e) || b.eval(e); }
            i = save;
            return l;
        }

        Node or() {
            Node l = xor();
            while (true) {
                int save = i;
                ws();
                if (s.startsWith("|", i) || s.startsWith("∨", i) || s.startsWith("+", i)) { i++; Node a = l, b = xor(); l = e -> a.eval(e) || b.eval(e); }
                else { i = save; return l; }
            }
        }

        Node xor() {
            Node l = and();
            while (eat("^", "⊕")) { Node a = l, b = and(); l = e -> a.eval(e) ^ b.eval(e); }
            return l;
        }

        Node and() {
            Node l = not();
            while (true) {
                int save = i;
                if (eat("&", "∧", "*", "·")) { Node a = l, b = not(); l = e -> a.eval(e) && b.eval(e); continue; }
                ws();
                if (i < s.length() && (Character.isLetter(s.charAt(i)) || s.charAt(i) == '(' || s.charAt(i) == '!' || s.charAt(i) == '~' || s.charAt(i) == '¬')
                        && !(s.startsWith("->", i))) {
                    Node a = l, b = not();
                    l = e -> a.eval(e) && b.eval(e);
                    continue;
                }
                i = save;
                return l;
            }
        }

        Node not() {
            if (eat("!", "~", "¬")) { Node a = not(); return e -> !a.eval(e); }
            Node a = atom();
            ws();
            while (i < s.length() && s.charAt(i) == '\'') { i++; Node b = a; a = e -> !b.eval(e); ws(); }
            return a;
        }

        Node atom() {
            ws();
            if (i >= s.length()) throw new IllegalArgumentException("Unexpected end of expression");
            if (eat("(")) {
                Node n = iff();
                if (!eat(")")) throw new IllegalArgumentException("Missing ')'");
                return n;
            }
            char c = s.charAt(i);
            if (c == '0' || c == '1') { i++; boolean v = c == '1'; return e -> v; }
            if (Character.isLetter(c)) {
                String name = s.substring(i, i + 1);
                i++;
                if (i < s.length() && Character.isDigit(s.charAt(i))) { name += s.charAt(i); i++; }
                vars.add(name);
                String nm = name;
                return e -> e.get(nm);
            }
            throw new IllegalArgumentException("Unexpected '" + c + "' at position " + (i + 1));
        }
    }

    private static final class Parsed {
        Node n;
        List<String> vars;
    }

    private static Parsed parse(String text, List<String> force) {
        P p = new P(text);
        Parsed r = new Parsed();
        r.n = p.iff();
        p.ws();
        if (p.i < text.length()) throw new IllegalArgumentException("Unexpected '" + text.charAt(p.i) + "' at position " + (p.i + 1));
        Set<String> v = new TreeSet<>(p.vars);
        if (force != null) v.addAll(force);
        r.vars = force != null ? new ArrayList<>(force) : new ArrayList<>(v);
        for (String x : v) if (!r.vars.contains(x)) r.vars.add(x);
        if (r.vars.size() > 8) throw new IllegalArgumentException("At most 8 variables");
        return r;
    }

    private static boolean[] table(Parsed p) {
        int n = p.vars.size();
        boolean[] out = new boolean[1 << n];
        for (int m = 0; m < out.length; m++) {
            Map<String, Boolean> env = new HashMap<>();
            for (int b = 0; b < n; b++) env.put(p.vars.get(b), ((m >> (n - 1 - b)) & 1) == 1);
            out[m] = p.n.eval(env);
        }
        return out;
    }

    public static Map<String, Object> analyze(String expr, String other) {
        Parsed p = parse(expr, null);
        Parsed q = null;
        if (other != null && !other.trim().isEmpty()) {
            Parsed tmp = parse(other, null);
            Set<String> all = new TreeSet<>(p.vars);
            all.addAll(tmp.vars);
            List<String> vs = new ArrayList<>(all);
            p = parse(expr, vs);
            q = parse(other, vs);
        }
        boolean[] t = table(p);
        int n = p.vars.size();
        List<Object> rows = new ArrayList<>();
        int ones = 0;
        boolean[] t2 = q == null ? null : table(q);
        boolean eq = true;
        for (int m = 0; m < t.length; m++) {
            List<Integer> in = new ArrayList<>();
            for (int b = 0; b < n; b++) in.add((m >> (n - 1 - b)) & 1);
            if (t[m]) ones++;
            if (t2 != null && t[m] != t2[m]) eq = false;
            rows.add(Json.obj("in", in, "out", t[m] ? 1 : 0, "out2", t2 == null ? null : (t2[m] ? 1 : 0)));
        }
        List<Integer> minterms = new ArrayList<>();
        for (int m = 0; m < t.length; m++) if (t[m]) minterms.add(m);
        Map<String, Object> res = Json.obj("vars", p.vars, "rows", rows,
                "tautology", ones == t.length, "contradiction", ones == 0, "equivalent", t2 == null ? null : eq,
                "minimal", minimize(p.vars, minterms, List.of()));
        return res;
    }

    public static String minimize(List<String> vars, List<Integer> minterms, List<Integer> dontCare) {
        int n = vars.size();
        if (minterms.isEmpty()) return "0";
        Set<Integer> care = new TreeSet<>(minterms);
        Set<Integer> all = new TreeSet<>(care);
        all.addAll(dontCare);
        if (all.size() == (1 << n) && care.size() + dontCare.size() == (1 << n) && dontCare.isEmpty()) return "1";
        Set<long[]> dummy = null;
        List<int[]> cur = new ArrayList<>();
        for (int m : all) cur.add(new int[]{m, 0});
        Set<String> primes = new LinkedHashSet<>();
        Map<String, int[]> primeMap = new LinkedHashMap<>();
        while (!cur.isEmpty()) {
            Set<String> used = new HashSet<>();
            Map<String, int[]> next = new LinkedHashMap<>();
            for (int i = 0; i < cur.size(); i++)
                for (int j = i + 1; j < cur.size(); j++) {
                    int[] a = cur.get(i), b = cur.get(j);
                    if (a[1] != b[1]) continue;
                    int d = a[0] ^ b[0];
                    if (Integer.bitCount(d) == 1 && (d & a[1]) == 0) {
                        int[] c = {a[0] & b[0], a[1] | d};
                        next.put(c[0] + ":" + c[1], c);
                        used.add(a[0] + ":" + a[1]);
                        used.add(b[0] + ":" + b[1]);
                    }
                }
            for (int[] a : cur) if (!used.contains(a[0] + ":" + a[1])) primeMap.put(a[0] + ":" + a[1], a);
            cur = new ArrayList<>(next.values());
        }
        List<int[]> pl = new ArrayList<>(primeMap.values());
        Set<Integer> uncovered = new TreeSet<>(care);
        List<int[]> chosen = new ArrayList<>();
        while (!uncovered.isEmpty()) {
            int[] best = null;
            int bestCount = -1;
            for (int[] p : pl) {
                int c = 0;
                for (int m : uncovered) if ((m & ~p[1]) == p[0]) c++;
                if (c > bestCount || (c == bestCount && Integer.bitCount(p[1]) > Integer.bitCount(best[1]))) { best = p; bestCount = c; }
            }
            if (bestCount <= 0) break;
            chosen.add(best);
            int[] bb = best;
            uncovered.removeIf(m -> (m & ~bb[1]) == bb[0]);
        }
        List<String> terms = new ArrayList<>();
        for (int[] p : chosen) {
            StringBuilder sb = new StringBuilder();
            for (int b = 0; b < n; b++) {
                int bit = 1 << (n - 1 - b);
                if ((p[1] & bit) != 0) continue;
                sb.append(vars.get(b));
                if ((p[0] & bit) == 0) sb.append('\'');
            }
            terms.add(sb.length() == 0 ? "1" : sb.toString());
        }
        if (terms.contains("1")) return "1";
        return String.join(" + ", terms);
    }
}
