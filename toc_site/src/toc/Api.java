package toc;

import java.util.*;

public final class Api {
    private Api() {}


    private static Map<String, Object> preset(String id, String group, String name, String note, String text, List<String> tests) {
        return Json.obj("id", id, "group", group, "name", name, "note", note, "text", text, "tests", tests);
    }

    public static List<Object> presets() {
        List<Object> l = new ArrayList<>();
        l.add(preset("M1", "Book DFAs", "M1 (Fig 2.4)", "Accepts strings with at least one 1 and an even number of 0s after the last 1.",
                "start: q1\naccept: q2\nq1 0 q1\nq1 1 q2\nq2 0 q3\nq2 1 q2\nq3 0 q2\nq3 1 q2\n", List.of("1101", "0", "10", "100", "101000", "0101010101")));
        l.add(preset("M2", "Book DFAs", "M2 (Ex 2.1)", "L = strings that end in 1.",
                "start: q1\naccept: q2\nq1 0 q1\nq1 1 q2\nq2 0 q1\nq2 1 q2\n", List.of("1101", "110", "", "1")));
        l.add(preset("M3", "Book DFAs", "M3 (Ex 2.2)", "L = ε or strings that end in 0.",
                "start: q1\naccept: q1\nq1 0 q1\nq1 1 q2\nq2 0 q1\nq2 1 q2\n", List.of("", "10", "01", "110")));
        l.add(preset("M4", "Book DFAs", "M4 (Ex 2.2, five states)", "Strings that start and end with the same symbol.",
                "start: s\naccept: q1, r1\ns a q1\ns b r1\nq1 a q1\nq1 b q2\nq2 a q1\nq2 b q2\nr1 a r2\nr1 b r1\nr2 a r2\nr2 b r1\n", List.of("a", "b", "aa", "bb", "bab", "ab", "ba", "bbba")));
        l.add(preset("M5", "Book DFAs", "M5 (Ex 2.3)", "Running sum mod 3, R resets. Ex 2.5 string: 1 0 R 2 2 R 0 1 2.",
                "start: q0\naccept: q0\nq0 0 q0\nq0 1 q1\nq0 2 q2\nq0 R q0\nq1 0 q1\nq1 1 q2\nq1 2 q0\nq1 R q0\nq2 0 q2\nq2 1 q0\nq2 2 q1\nq2 R q0\n", List.of("10R22R012", "111", "12", "R")));
        l.add(preset("E1", "Book DFAs", "E1 (Fig 2.8)", "Odd number of 1s.",
                "start: qeven\naccept: qodd\nqeven 0 qeven\nqeven 1 qodd\nqodd 0 qodd\nqodd 1 qeven\n", List.of("1", "11", "0110", "10101")));
        l.add(preset("E2", "Book DFAs", "E2 (Fig 2.9)", "Contains 001 as a substring.",
                "start: q\naccept: q001\nq 0 q0\nq 1 q\nq0 0 q00\nq0 1 q\nq00 0 q00\nq00 1 q001\nq001 0,1 q001\n", List.of("0010", "1001", "001", "11111110011111", "11", "0000")));
        l.add(preset("N1", "Book NFAs", "N1 (Fig 2.10)", "Contains 101 or 11 as a substring.",
                "start: q1\naccept: q4\nq1 0 q1\nq1 1 q1,q2\nq2 0 q3\nq2 ε q3\nq3 1 q4\nq4 0,1 q4\n", List.of("010110", "010", "101", "11")));
        l.add(preset("N2", "Book NFAs", "N2 (Fig 2.13)", "A 1 in the third position from the end. Minimal DFA has 8 states.",
                "start: q1\naccept: q4\nq1 0,1 q1\nq1 1 q2\nq2 0,1 q3\nq3 0,1 q4\n", List.of("000100", "0011", "100", "111")));
        l.add(preset("N3", "Book NFAs", "N3 (Ex 2.9)", "0^k where k is a multiple of 2 or 3.",
                "start: q1\naccept: q2, q4\nq1 ε q2,q4\nq2 0 q3\nq3 0 q2\nq4 0 q5\nq5 0 q6\nq6 0 q4\n", List.of("", "00", "000", "0000", "000000", "0", "00000")));
        l.add(preset("N4", "Book NFAs", "N4 (Ex 2.10 / 2.12)", "Subset construction: 8 subsets, 6 reachable states.",
                "start: 1\naccept: 1\n1 b 2\n1 ε 3\n2 a 2,3\n2 b 3\n3 a 1\n", List.of("", "a", "baba", "baa", "b", "bb", "babba")));
        l.add(preset("Ex217", "State elimination", "DFA of Ex 2.17", "Eliminating 2 then 1 gives a*b(a∪b)*.",
                "start: 1\naccept: 2\n1 a 1\n1 b 2\n2 a,b 2\n", List.of("b", "aab", "a", "")));
        l.add(preset("EndsA", "State elimination", "DFA ending with 'a' (page 88)", "Result b*a(bb*a ∪ a)* from the book's rule-based example.",
                "start: A\naccept: C\nA a C\nA b B\nB a C\nB b B\nC a C\nC b B\n", List.of("a", "ba", "bba", "ab", "")));
        return l;
    }

    @SuppressWarnings("unchecked")
    private static List<String> strList(Object o) {
        List<String> r = new ArrayList<>();
        if (o instanceof List) for (Object x : (List<Object>) o) r.add(String.valueOf(x));
        return r;
    }

    private static Fa machine(Map<String, Object> b, String key) {
        String t = Json.str(b, key, "");
        if (t.isBlank()) throw new IllegalArgumentException("Machine text is empty");
        return Fa.parse(t);
    }

    private static Map<String, Object> runAll(Fa f, List<String> tests) {
        List<Object> out = new ArrayList<>();
        for (String t : tests) {
            Map<String, Object> r = f.run(t);
            out.add(Json.obj("input", t.isEmpty() ? "ε" : t, "accepted", r.get("accepted"), "error", r.get("error")));
        }
        return Json.obj("results", out);
    }

    public static Object route(String path, Map<String, Object> b) {
        switch (path) {
            case "presets":
                return presets();
            case "fa/info": {
                Fa f = machine(b, "text");
                return Json.obj("machine", f.toJson());
            }
            case "fa/run": {
                Fa f = machine(b, "text");
                return Json.obj("machine", f.toJson(), "run", f.run(Json.str(b, "input", "")));
            }
            case "fa/batch": {
                Fa f = machine(b, "text");
                return runAll(f, strList(b.get("tests")));
            }
            case "fa/determinize": {
                Fa f = machine(b, "text");
                Fa.Det d = f.determinize(Json.bool(b, "full", false));
                return Json.obj("machine", f.toJson(), "dfa", d.dfa.toJson(), "rows", d.rows, "start", d.startName,
                        "startNote", "E({" + f.start + "}) = " + Fa.subsetName(f, f.closure(List.of(f.start))));
            }
            case "fa/minimize": {
                Fa f = machine(b, "text");
                Fa m = f.minimized();
                return Json.obj("machine", f.toJson(), "min", m.toJson(), "states", m.states.size());
            }
            case "fa/toregex": {
                Fa f = machine(b, "text");
                List<String> order = new ArrayList<>();
                for (String s : Json.str(b, "order", "").split("[,\\s]+")) if (!s.isEmpty()) order.add(s);
                Map<String, Object> r = Elim.run(f, order);
                r.put("machine", f.toJson());
                return r;
            }
            case "fa/enumerate": {
                Fa f = machine(b, "text");
                return Json.obj("strings", f.enumerate(Json.intv(b, "maxLen", 6), Json.intv(b, "max", 60)));
            }
            case "regex": {
                Re r = Re.parse(Json.str(b, "regex", ""));
                List<Object> stages = new ArrayList<>();
                Fa nfa = r.toNfaWithStages(stages);
                Fa.Det d = nfa.determinize(false);
                Fa min = d.dfa.minimized();
                List<String> tests = strList(b.get("tests"));
                Map<String, Object> out = Json.obj("parsed", r.toString(), "stages", stages, "nfa", nfa.toJson(),
                        "dfa", d.dfa.toJson(), "dfaRows", d.rows, "min", min.toJson(), "nfaStates", nfa.states.size(),
                        "dfaStates", d.dfa.states.size(), "minStates", min.states.size());
                out.put("tests", runAll(nfa, tests).get("results"));
                out.put("samples", min.enumerate(Json.intv(b, "maxLen", 5), 40));
                return out;
            }
            case "ops": {
                Fa x = machine(b, "a"), y = machine(b, "b");
                String op = Json.str(b, "op", "union");
                Fa r;
                String how;
                switch (op) {
                    case "union": r = Fa.product(x, y, true, true); how = "Product construction (Theorem 2.1): states are pairs, accept if either is accepting"; break;
                    case "unionNfa": r = Fa.unionNfa(x, y); how = "NFA construction (Theorem 2.5): new start state with ε arrows to both start states"; break;
                    case "intersection": r = Fa.product(x, y, false, true); how = "Product construction: accept if both are accepting"; break;
                    case "concat": r = Fa.concatNfa(x, y); how = "NFA construction (Theorem 2.6): ε arrows from accept states of A to start of B"; break;
                    case "star": r = Fa.starNfa(x); how = "NFA construction (Theorem 2.7): new accepting start state with ε arrows back"; break;
                    default: throw new IllegalArgumentException("Unknown operation " + op);
                }
                return Json.obj("result", r.toJson(), "how", how, "a", x.toJson(), "b", op.equals("star") ? null : y.toJson(),
                        "min", r.minimized().toJson());
            }
            case "equiv": {
                Fa x = machine(b, "a"), y = machine(b, "b");
                String c = Fa.counterexample(x, y);
                return Json.obj("equivalent", c == null, "counterexample", c);
            }
            case "pattern": {
                Fa f = Pattern.build(Json.str(b, "kind", "exact"), Json.str(b, "word", ""), Json.str(b, "extra", ""), Json.bool(b, "other", true));
                List<String> tests = strList(b.get("tests"));
                Map<String, Object> out = Json.obj("machine", f.toJson());
                out.put("tests", runAll(f, tests).get("results"));
                return out;
            }
            case "modk": {
                Fa f = Pattern.modk(Json.intv(b, "k", 3), "0,1");
                return Json.obj("machine", f.toJson());
            }
            case "sets": return Discrete.sets(Json.str(b, "a", ""), Json.str(b, "b", ""), Json.str(b, "u", ""));
            case "tuples": return Discrete.tuples(Json.str(b, "a", ""), Json.intv(b, "k", 2));
            case "relation": return Discrete.relation(Json.str(b, "pairs", ""), Json.str(b, "dom", ""), Json.str(b, "cod", ""));
            case "graph": return Discrete.graph(Json.str(b, "nodes", ""), Json.str(b, "edges", ""), Json.bool(b, "directed", false));
            case "strings": return Discrete.strings(Json.str(b, "w", ""), Json.str(b, "x", ""));
            case "languages": return Discrete.languages(Json.str(b, "l1", ""), Json.str(b, "l2", ""), Json.str(b, "sigma", "0,1"), Json.intv(b, "n", 3));
            case "proof": return Discrete.proof(Json.str(b, "kind", "sum"), Json.intv(b, "n", 20));
            case "bool": return Logic.analyze(Json.str(b, "expr", ""), Json.str(b, "other", ""));
            case "fsm/traffic": return Fsm.traffic(strList(b.get("inputs")));
            case "fsm/design": return Fsm.trafficDesign();
            case "fsm/door": return Fsm.door(strList(b.get("inputs")));
            case "board": return board();
            default:
                throw new IllegalArgumentException("Unknown endpoint: " + path);
        }
    }

    private static Map<String, Object> item(String id, String title, String statement, Fa f, String note, List<String> tests, String regex) {
        Map<String, Object> m = Json.obj("id", id, "title", title, "statement", statement, "note", note);
        if (f != null) {
            m.put("machine", f.toJson());
            m.put("tests", runAll(f, tests).get("results"));
        }
        if (regex != null) m.put("regex", regex);
        return m;
    }

    private static Map<String, Object> board() {
        List<Object> items = new ArrayList<>();
        String t = "BAD";
        List<String> pw = List.of("BAD", "BADD", "BA", "bad", "XBAD", "");
        items.add(item("Q1", "Q1 — password exactly \"BAD\"", "DFA over Σ = keyboard that accepts only the string BAD. State R is the dead (reject) state.",
                Pattern.build("exact", t, "", true), "Any key outside the path B→A→D goes to R, and R never leaves.", pw, null));
        items.add(item("Q2", "Q2 — strings that END with BAD", "DFA over Σ = keyboard. After a mismatch the machine falls back to the longest suffix that is still a prefix of BAD.",
                Pattern.build("ends", t, "", true), "KMP-style fallback: reading B always returns to q1; other keys return to q0.", List.of("BAD", "XBAD", "BADBAD", "BADX", "BBAD", "BABAD", "BA"), null));
        items.add(item("Q3", "Q3 — strings that START with BAD", "DFA over Σ = keyboard. Once BAD is read, the machine accepts everything after it.",
                Pattern.build("starts", t, "", true), "q3 is an accepting trap; a wrong first three symbols lead to dead state R.", List.of("BAD", "BADXYZ", "BA", "XBAD", "BAB"), null));
        Re quiz = Re.parse("(a∪b*)a+b+");
        Fa qn = quiz.toNfa();
        Fa qd = qn.determinize(false).dfa;
        Map<String, Object> qi = item("Quiz1", "Quiz — (a ∪ b*) a⁺ b⁺, Σ = {a,b}", "Draw the NFA (book construction, Lemma 2.1) and the DFA (subset construction, then minimised).",
                qn, "The NFA follows the book's construction exactly. DFA via subset construction is below; the minimal DFA is the smallest machine.",
                List.of("ab", "aab", "bab", "abb", "bbaab", "a", "b", "ba"), quiz.toString());
        qi.put("dfa", qd.toJson());
        qi.put("min", qd.minimized().toJson());
        items.add(qi);
        Re r2 = Re.parse("((aa)*∪(bb)*)+");
        Fa n2 = r2.toNfa();
        Re r2star = Re.parse("((aa)*∪(bb)*)*");
        Map<String, Object> i2 = item("Quiz2", "[(aa)* ∪ (bb)*]⁺, Σ = {a,b}", "Since ε ∈ L((aa)* ∪ (bb)*), R⁺ = R* here (the book: R⁺ ∪ ε = R*).",
                n2, "Equivalence with the star version: " + (Fa.counterexample(n2, r2star.toNfa()) == null ? "verified equal." : "not equal."),
                List.of("", "aa", "bb", "aabb", "bbaa", "a", "aab", "aaaa", "bbbbaa"), r2.toString());
        i2.put("min", n2.determinize(false).dfa.minimized().toJson());
        items.add(i2);
        Re r3 = Re.parse("a*(b∪bab)b*");
        Fa n3 = r3.toNfa();
        Map<String, Object> i3 = item("Quiz3", "NFA for a*(b ∪ bab)b*, Σ = {a,b}", "Built piece by piece with the closure constructions (union, concatenation, star).",
                n3, "Open it in the Regex tab to see every construction stage.", List.of("b", "ab", "bab", "aabab", "abbb", "ba", "bb", "babb"), r3.toString());
        items.add(i3);
        Re cpp = Re.parse("(+|-|ε)([0-9]+|[0-9]+.[0-9]*|[0-9]*.[0-9]+)");
        Fa cn = cpp.toNfa().determinize(false).dfa.minimized();
        items.add(item("Cpp", "Regex for C++ integer and floating-point constants", "Book answer (Section 2.3): (+ ∪ - ∪ ε)(D⁺ ∪ D⁺.D* ∪ D*.D⁺) where D = 0…9.",
                cn, "Tested on the book's examples 72, 3.14159, +7., -.01 plus negative cases.", List.of("72", "3.14159", "+7.", "-.01", ".", "+", "1.2.3", "7e3"),
                "(+ ∪ - ∪ ε)(D⁺ ∪ D⁺.D* ∪ D*.D⁺)"));
        return Json.obj("items", items);
    }
}
