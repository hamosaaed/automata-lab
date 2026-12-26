package toc;

import java.util.*;

public final class Elim {
    private Elim() {}

    public static Map<String, Object> run(Fa f, List<String> order) {
        if (f.start == null) throw new IllegalArgumentException("Machine has no start state");
        String S = Fa.fresh("S", f.states), A = Fa.fresh("A", f.states);
        Map<String, Map<String, Re>> g = new LinkedHashMap<>();
        List<String> nodes = new ArrayList<>();
        nodes.add(S);
        nodes.addAll(f.states);
        nodes.add(A);
        for (String n : nodes) g.put(n, new LinkedHashMap<>());
        put(g, S, f.start, Re.EPSILON);
        for (String a : f.accept) put(g, a, A, Re.EPSILON);
        List<String> syms = new ArrayList<>(f.symbols());
        syms.add(Fa.EPS);
        for (String s : f.states)
            for (String a : syms)
                for (String t : f.targets(s, a)) put(g, s, t, a.equals(Fa.EPS) ? Re.EPSILON : Re.sym(a));
        List<Object> steps = new ArrayList<>();
        steps.add(Json.obj("removed", null, "title", "Add new start " + S + " and accept " + A + " (GNFA)", "edges", edges(g)));
        List<String> ord = new ArrayList<>();
        if (order != null && !order.isEmpty()) {
            for (String s : order) {
                if (!f.states.contains(s)) throw new IllegalArgumentException("Unknown state in order: " + s);
                if (!ord.contains(s)) ord.add(s);
            }
        }
        for (String s : f.states) if (!ord.contains(s)) ord.add(s);
        for (String q : ord) {
            Re loop = g.get(q).get(q);
            Re mid = loop == null ? Re.EPSILON : Re.star(loop);
            List<String> ins = new ArrayList<>(), outs = new ArrayList<>();
            for (String i : g.keySet()) if (!i.equals(q) && g.get(i).containsKey(q)) ins.add(i);
            for (String j : g.get(q).keySet()) if (!j.equals(q)) outs.add(j);
            List<Object> notes = new ArrayList<>();
            for (String i : ins)
                for (String j : outs) {
                    Re via = Re.cat(Re.cat(g.get(i).get(q), mid), g.get(q).get(j));
                    Re old = g.get(i).get(j);
                    Re nw = old == null ? via : Re.union(old, via);
                    notes.add(Json.obj("from", i, "to", j, "old", old == null ? "∅" : old.toString(), "via", via.toString(), "new", nw.toString()));
                    g.get(i).put(j, nw);
                }
            g.remove(q);
            for (Map<String, Re> m : g.values()) m.remove(q);
            steps.add(Json.obj("removed", q, "title", "Rip out " + q, "loop", loop == null ? null : loop.toString(), "updates", notes, "edges", edges(g)));
        }
        Re result = g.get(S).get(A);
        if (result == null) result = Re.NOTHING;
        Fa back = result.toNfa();
        String verified = null;
        Boolean equal = null;
        if (!f.other) {
            String cex = Fa.counterexample(f, back);
            equal = cex == null;
            verified = cex;
        }
        return Json.obj("regex", result.toString(), "steps", steps, "order", ord, "verified", equal, "counterexample", verified);
    }

    private static void put(Map<String, Map<String, Re>> g, String a, String b, Re r) {
        Re old = g.get(a).get(b);
        g.get(a).put(b, old == null ? r : Re.union(old, r));
    }

    private static List<Object> edges(Map<String, Map<String, Re>> g) {
        List<Object> out = new ArrayList<>();
        for (Map.Entry<String, Map<String, Re>> e : g.entrySet())
            for (Map.Entry<String, Re> t : e.getValue().entrySet())
                out.add(Json.obj("from", e.getKey(), "to", t.getKey(), "label", t.getValue().toString()));
        return out;
    }
}
