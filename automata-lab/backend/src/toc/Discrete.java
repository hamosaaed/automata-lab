package toc;

import java.math.BigInteger;
import java.util.*;
import java.util.stream.Collectors;

public final class Discrete {
    private Discrete() {}

    public static List<String> items(String t) {
        List<String> out = new ArrayList<>();
        if (t == null) return out;
        String s = t.trim();
        if (s.startsWith("{") && s.endsWith("}")) s = s.substring(1, s.length() - 1);
        for (String p : s.split("[,;]")) {
            String x = p.trim();
            if (!x.isEmpty() && !out.contains(x)) out.add(x);
        }
        return out;
    }

    private static String set(Collection<String> c) {
        return c.isEmpty() ? "∅" : "{" + String.join(", ", c) + "}";
    }

    public static Map<String, Object> sets(String a, String b, String u) {
        List<String> A = items(a), B = items(b), U = items(u);
        List<String> un = new ArrayList<>(A);
        for (String x : B) if (!un.contains(x)) un.add(x);
        List<String> in = A.stream().filter(B::contains).collect(Collectors.toList());
        List<String> ab = A.stream().filter(x -> !B.contains(x)).collect(Collectors.toList());
        List<String> ba = B.stream().filter(x -> !A.contains(x)).collect(Collectors.toList());
        List<String> sym = new ArrayList<>(ab);
        sym.addAll(ba);
        Map<String, Object> r = Json.obj("A", set(A), "B", set(B), "sizeA", A.size(), "sizeB", B.size(),
                "union", set(un), "intersection", set(in), "AminusB", set(ab), "BminusA", set(ba), "symmetric", set(sym),
                "AsubB", B.containsAll(A), "BsubA", A.containsAll(B), "disjoint", in.isEmpty());
        if (!U.isEmpty()) {
            r.put("complementA", set(U.stream().filter(x -> !A.contains(x)).collect(Collectors.toList())));
            r.put("complementB", set(U.stream().filter(x -> !B.contains(x)).collect(Collectors.toList())));
        }
        r.put("powerSizeA", BigInteger.TWO.pow(A.size()).toString());
        r.put("cartSize", (long) A.size() * B.size());
        if (A.size() <= 8) r.put("powerA", power(A));
        if (B.size() <= 8) r.put("powerB", power(B));
        if ((long) A.size() * B.size() <= 400) {
            List<String> pr = new ArrayList<>();
            for (String x : A) for (String y : B) pr.add("(" + x + ", " + y + ")");
            r.put("cartesian", pr);
        }
        return r;
    }

    private static List<String> power(List<String> a) {
        List<String> out = new ArrayList<>();
        int n = a.size();
        List<Integer> masks = new ArrayList<>();
        for (int m = 0; m < (1 << n); m++) masks.add(m);
        masks.sort(Comparator.comparingInt(Integer::bitCount).thenComparingInt(m -> m));
        for (int m : masks) {
            List<String> s = new ArrayList<>();
            for (int i = 0; i < n; i++) if ((m >> i & 1) == 1) s.add(a.get(i));
            out.add(set(s));
        }
        return out;
    }

    public static Map<String, Object> tuples(String a, int k) {
        List<String> A = items(a);
        if (k < 1 || k > 6) throw new IllegalArgumentException("k must be 1..6");
        double size = Math.pow(A.size(), k);
        Map<String, Object> r = Json.obj("size", (long) size, "k", k);
        if (size <= 500) {
            List<String> out = new ArrayList<>();
            gen(A, k, new ArrayList<>(), out);
            r.put("tuples", out);
        }
        return r;
    }

    private static void gen(List<String> a, int k, List<String> cur, List<String> out) {
        if (cur.size() == k) { out.add("(" + String.join(", ", cur) + ")"); return; }
        for (String x : a) { cur.add(x); gen(a, k, cur, out); cur.remove(cur.size() - 1); }
    }

    public static Map<String, Object> relation(String pairs, String dom, String cod) {
        List<String[]> R = new ArrayList<>();
        for (String p : pairs.split("\\)\\s*,?")) {
            String t = p.replace("(", "").trim();
            if (t.isEmpty()) continue;
            String[] xy = t.split("\\s*[,:]\\s*");
            if (xy.length != 2) throw new IllegalArgumentException("Bad pair: " + p);
            R.add(new String[]{xy[0].trim(), xy[1].trim()});
        }
        List<String> A = items(dom), B = items(cod);
        if (A.isEmpty()) for (String[] p : R) if (!A.contains(p[0])) A.add(p[0]);
        if (B.isEmpty()) for (String[] p : R) if (!B.contains(p[1])) B.add(p[1]);
        Set<String> rs = new HashSet<>();
        for (String[] p : R) rs.add(p[0] + "\u0000" + p[1]);
        List<String> domain = new ArrayList<>(), range = new ArrayList<>();
        for (String[] p : R) {
            if (!domain.contains(p[0])) domain.add(p[0]);
            if (!range.contains(p[1])) range.add(p[1]);
        }
        Map<String, Set<String>> img = new LinkedHashMap<>();
        for (String x : A) img.put(x, new LinkedHashSet<>());
        for (String[] p : R) img.computeIfAbsent(p[0], k -> new LinkedHashSet<>()).add(p[1]);
        boolean total = A.stream().allMatch(x -> img.get(x).size() >= 1);
        boolean single = img.values().stream().allMatch(s -> s.size() <= 1);
        boolean isFunc = total && single;
        Map<String, Set<String>> pre = new LinkedHashMap<>();
        for (String y : B) pre.put(y, new LinkedHashSet<>());
        for (String[] p : R) pre.computeIfAbsent(p[1], k -> new LinkedHashSet<>()).add(p[0]);
        boolean inj = single && pre.values().stream().allMatch(s -> s.size() <= 1);
        boolean sur = B.stream().allMatch(y -> !pre.get(y).isEmpty());
        Map<String, Object> r = Json.obj("pairs", R.stream().map(p -> "(" + p[0] + ", " + p[1] + ")").collect(Collectors.toList()),
                "domainFirstElements", set(domain), "domainDeclared", set(A), "codomain", set(B), "range", set(range),
                "domainMismatch", !new HashSet<>(domain).equals(new HashSet<>(A)),
                "isFunction", isFunc, "partialFunction", single && !total, "functionFailure", isFunc ? null : (!single ? "some input has more than one output" : "some element of the domain has no output"),
                "injective", isFunc && inj, "surjective", isFunc && sur, "bijective", isFunc && inj && sur);
        if (new HashSet<>(A).equals(new HashSet<>(B)) || B.containsAll(A) && A.containsAll(B)) {
            boolean refl = A.stream().allMatch(x -> rs.contains(x + "\u0000" + x));
            boolean symm = R.stream().allMatch(p -> rs.contains(p[1] + "\u0000" + p[0]));
            boolean anti = R.stream().allMatch(p -> p[0].equals(p[1]) || !rs.contains(p[1] + "\u0000" + p[0]));
            boolean trans = true;
            for (String[] p : R) for (String[] q : R) if (p[1].equals(q[0]) && !rs.contains(p[0] + "\u0000" + q[1])) trans = false;
            r.put("reflexive", refl);
            r.put("symmetric", symm);
            r.put("antisymmetric", anti);
            r.put("transitive", trans);
            r.put("equivalence", refl && symm && trans);
            r.put("partialOrder", refl && anti && trans);
        }
        r.put("inverse", R.stream().map(p -> "(" + p[1] + ", " + p[0] + ")").collect(Collectors.toList()));
        return r;
    }

    public static Map<String, Object> graph(String nodes, String edges, boolean directed) {
        List<String> V = items(nodes);
        List<String[]> E = new ArrayList<>();
        for (String p : edges.split("[,;\\n]")) {
            String t = p.trim().replace("(", "").replace(")", "");
            if (t.isEmpty()) continue;
            String[] xy = t.split("\\s*(->|-|:|\\s)\\s*");
            if (xy.length != 2) throw new IllegalArgumentException("Bad edge: " + p.trim());
            for (String x : xy) if (!V.contains(x)) V.add(x);
            E.add(xy);
        }
        Map<String, Integer> deg = new LinkedHashMap<>(), in = new LinkedHashMap<>(), out = new LinkedHashMap<>();
        for (String v : V) { deg.put(v, 0); in.put(v, 0); out.put(v, 0); }
        Map<String, Set<String>> adj = new LinkedHashMap<>(), und = new LinkedHashMap<>();
        for (String v : V) { adj.put(v, new LinkedHashSet<>()); und.put(v, new LinkedHashSet<>()); }
        for (String[] e : E) {
            deg.merge(e[0], 1, Integer::sum);
            deg.merge(e[1], 1, Integer::sum);
            out.merge(e[0], 1, Integer::sum);
            in.merge(e[1], 1, Integer::sum);
            adj.get(e[0]).add(e[1]);
            if (!directed) adj.get(e[1]).add(e[0]);
            und.get(e[0]).add(e[1]);
            und.get(e[1]).add(e[0]);
        }
        List<Object> comps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String v : V) {
            if (seen.contains(v)) continue;
            List<String> c = new ArrayList<>();
            Deque<String> q = new ArrayDeque<>();
            q.add(v);
            seen.add(v);
            while (!q.isEmpty()) {
                String x = q.poll();
                c.add(x);
                for (String y : und.get(x)) if (seen.add(y)) q.add(y);
            }
            comps.add(set(c));
        }
        int sum = deg.values().stream().mapToInt(Integer::intValue).sum();
        long odd = deg.values().stream().filter(d -> d % 2 == 1).count();
        Map<String, Integer> color = new HashMap<>();
        boolean bip = true;
        for (String s : V) {
            if (color.containsKey(s)) continue;
            color.put(s, 0);
            Deque<String> q = new ArrayDeque<>();
            q.add(s);
            while (!q.isEmpty()) {
                String x = q.poll();
                for (String y : und.get(x)) {
                    if (!color.containsKey(y)) { color.put(y, 1 - color.get(x)); q.add(y); }
                    else if (color.get(y).equals(color.get(x))) bip = false;
                }
            }
        }
        Map<String, Object> r = Json.obj("vertices", V, "edges", E.stream().map(e -> e[0] + (directed ? "→" : "—") + e[1]).collect(Collectors.toList()),
                "degrees", deg, "degreeSum", sum, "edgeCount", E.size(), "handshake", sum == 2 * E.size(),
                "oddVertices", odd, "components", comps, "connected", comps.size() <= 1, "bipartite", bip,
                "eulerCircuit", !directed && comps.size() <= 1 && odd == 0, "eulerPath", !directed && comps.size() <= 1 && (odd == 0 || odd == 2));
        if (directed) { r.put("inDegrees", in); r.put("outDegrees", out); }
        return r;
    }

    public static Map<String, Object> strings(String w, String x) {
        int[] a = w.codePoints().toArray();
        List<String> pre = new ArrayList<>(), suf = new ArrayList<>(), sub = new ArrayList<>();
        for (int i = 0; i <= a.length; i++) pre.add(a.length == 0 ? "ε" : i == 0 ? "ε" : new String(a, 0, i));
        for (int i = 0; i <= a.length; i++) suf.add(i == a.length ? "ε" : new String(a, i, a.length - i));
        Set<String> subs = new LinkedHashSet<>();
        subs.add("ε");
        for (int i = 0; i < a.length; i++) for (int j = i + 1; j <= a.length; j++) subs.add(new String(a, i, j - i));
        sub.addAll(subs);
        String rev = new StringBuilder(w).reverse().toString();
        return Json.obj("w", w.isEmpty() ? "ε" : w, "x", x.isEmpty() ? "ε" : x, "length", a.length,
                "concat", w + x, "reverse", rev.isEmpty() ? "ε" : rev, "palindrome", rev.equals(w),
                "prefixes", pre, "suffixes", suf, "substrings", sub,
                "wIsPrefixOfX", x.startsWith(w), "wIsSuffixOfX", x.endsWith(w), "wIsSubstringOfX", x.contains(w),
                "shortlexWBeforeX", w.length() != x.length() ? w.length() < x.length() : w.compareTo(x) < 0);
    }

    public static Map<String, Object> languages(String l1, String l2, String sigma, int n) {
        List<String> L1 = lang(l1), L2 = lang(l2), S = items(sigma);
        if (n < 0 || n > 6) throw new IllegalArgumentException("n must be 0..6");
        List<String> un = new ArrayList<>(L1);
        for (String x : L2) if (!un.contains(x)) un.add(x);
        Set<String> cat = new LinkedHashSet<>();
        for (String x : L1) for (String y : L2) cat.add(x + y);
        List<String> star = new ArrayList<>();
        Set<String> cur = new LinkedHashSet<>(List.of(""));
        Set<String> all = new LinkedHashSet<>(cur);
        for (int i = 0; i < n; i++) {
            Set<String> nx = new LinkedHashSet<>();
            for (String c : cur) for (String x : L1) nx.add(c + x);
            all.addAll(nx);
            cur = nx;
            if (all.size() > 300) break;
        }
        for (String s : all) star.add(s.isEmpty() ? "ε" : s);
        List<String> sigStar = new ArrayList<>();
        List<String> level = new ArrayList<>(List.of(""));
        sigStar.add("ε");
        for (int i = 0; i < n && sigStar.size() < 300; i++) {
            List<String> nx = new ArrayList<>();
            for (String p : level) for (String c : S) nx.add(p + c);
            sigStar.addAll(nx);
            level = nx;
        }
        return Json.obj("union", wrap(un), "concat", wrap(new ArrayList<>(cat)), "starOfL1", star, "sigmaStar", sigStar);
    }

    private static List<String> wrap(List<String> l) {
        return l.stream().map(s -> s.isEmpty() ? "ε" : s).collect(Collectors.toList());
    }

    private static List<String> lang(String t) {
        List<String> out = new ArrayList<>();
        for (String s : items(t)) out.add(s.equals("ε") ? "" : s);
        return out;
    }

    public static Map<String, Object> proof(String kind, int n) {
        if (n < 1 || n > 2000) throw new IllegalArgumentException("n must be 1..2000");
        List<Object> rows = new ArrayList<>();
        boolean all = true;
        switch (kind) {
            case "sum": {
                BigInteger s = BigInteger.ZERO;
                for (int i = 1; i <= n; i++) {
                    s = s.add(BigInteger.valueOf(i));
                    BigInteger f = BigInteger.valueOf((long) i * (i + 1) / 2);
                    all &= s.equals(f);
                    if (i <= 12) rows.add(Json.obj("n", i, "lhs", s.toString(), "rhs", f.toString(), "ok", s.equals(f)));
                }
                return Json.obj("claim", "1 + 2 + … + n = n(n+1)/2", "checked", n, "allHold", all, "rows", rows,
                        "base", "n = 1: 1 = 1·2/2", "step", "Assume it holds for n. Then 1+…+n+(n+1) = n(n+1)/2 + (n+1) = (n+1)(n+2)/2, which is the claim for n+1.");
            }
            case "odd": {
                long s = 0;
                for (int i = 1; i <= n; i++) {
                    s += 2L * i - 1;
                    all &= s == (long) i * i;
                    if (i <= 12) rows.add(Json.obj("n", i, "lhs", s, "rhs", (long) i * i, "ok", s == (long) i * i));
                }
                return Json.obj("claim", "1 + 3 + 5 + … + (2n−1) = n²", "checked", n, "allHold", all, "rows", rows,
                        "base", "n = 1: 1 = 1²", "step", "n² + (2n+1) = (n+1)².");
            }
            case "sqrt2": {
                List<Object> hits = new ArrayList<>();
                for (long q = 1; q <= n; q++) {
                    long p2 = 2 * q * q;
                    long p = (long) Math.sqrt((double) p2);
                    if (p * p == p2) hits.add(Json.obj("p", p, "q", q));
                }
                long bestP = 0, bestQ = 1;
                double bestErr = 1e9;
                for (long q = 1; q <= n; q++) {
                    long p = Math.round(Math.sqrt(2.0) * q);
                    double err = Math.abs(p * p - 2.0 * q * q);
                    if (err < bestErr) { bestErr = err; bestP = p; bestQ = q; }
                    if (q <= 12) rows.add(Json.obj("q", q, "p", p, "p2", p * p, "twoQ2", 2 * q * q, "diff", p * p - 2 * q * q));
                }
                return Json.obj("claim", "√2 is irrational", "checked", n, "allHold", hits.isEmpty(), "counterexamples", hits, "rows", rows,
                        "bestP", bestP, "bestQ", bestQ,
                        "base", "Assume √2 = p/q in lowest terms.", "step", "Then p² = 2q², so p is even, p = 2k, so q² = 2k², so q is even too — contradicting lowest terms.");
            }
            default:
                throw new IllegalArgumentException("Unknown proof: " + kind);
        }
    }
}
