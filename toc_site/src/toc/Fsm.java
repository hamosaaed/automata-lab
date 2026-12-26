package toc;

import java.util.*;

public final class Fsm {
    private Fsm() {}

    private static final String[] TL_STATES = {"S0", "S1", "S2", "S3"};

    private static int tlNext(int s, int ta, int tb) {
        switch (s) {
            case 0: return ta == 1 ? 0 : 1;
            case 1: return 2;
            case 2: return tb == 1 ? 2 : 3;
            default: return 0;
        }
    }

    private static final String[][] TL_OUT = {{"green", "red"}, {"yellow", "red"}, {"red", "green"}, {"red", "yellow"}};
    private static final String[] COLOR_BITS = {"green=00", "yellow=01", "red=10"};

    private static int colorCode(String c) { return c.equals("green") ? 0 : c.equals("yellow") ? 1 : 2; }

    public static Map<String, Object> traffic(List<String> seq) {
        int s = 0;
        List<Object> trace = new ArrayList<>();
        trace.add(Json.obj("t", 0, "ta", null, "tb", null, "state", TL_STATES[s], "la", TL_OUT[s][0], "lb", TL_OUT[s][1]));
        int t = 0;
        for (String in : seq) {
            String x = in.trim();
            if (x.length() != 2 || !x.matches("[01]{2}")) throw new IllegalArgumentException("Each input must be 2 bits TA TB, e.g. 10");
            int ta = x.charAt(0) - '0', tb = x.charAt(1) - '0';
            s = tlNext(s, ta, tb);
            t++;
            trace.add(Json.obj("t", t, "ta", ta, "tb", tb, "state", TL_STATES[s], "la", TL_OUT[s][0], "lb", TL_OUT[s][1]));
        }
        return Json.obj("trace", trace);
    }

    public static Map<String, Object> trafficDesign() {
        List<String> vars = List.of("S1", "S0", "TA", "TB");
        List<String> v = List.of("A", "B", "C", "D");
        List<Integer> s1 = new ArrayList<>(), s0 = new ArrayList<>(), dc = new ArrayList<>();
        List<Object> rows = new ArrayList<>();
        for (int m = 0; m < 16; m++) {
            int st = m >> 2, ta = (m >> 1) & 1, tb = m & 1;
            int n = tlNext(st, ta, tb);
            if ((n >> 1) == 1) s1.add(m);
            if ((n & 1) == 1) s0.add(m);
            rows.add(Json.obj("cur", st >> 1 & 1 | 0, "s1", st >> 1, "s0", st & 1, "ta", ta, "tb", tb, "n1", n >> 1, "n0", n & 1));
        }
        String ns1 = back(Logic.minimize(v, s1, dc));
        String ns0 = back(Logic.minimize(v, s0, dc));
        List<Integer> la1 = new ArrayList<>(), la0 = new ArrayList<>(), lb1 = new ArrayList<>(), lb0 = new ArrayList<>();
        for (int m = 0; m < 4; m++) {
            int a = colorCode(TL_OUT[m][0]), b = colorCode(TL_OUT[m][1]);
            if ((a >> 1) == 1) la1.add(m);
            if ((a & 1) == 1) la0.add(m);
            if ((b >> 1) == 1) lb1.add(m);
            if ((b & 1) == 1) lb0.add(m);
        }
        List<String> sv = List.of("S1", "S0");
        List<Object> outs = new ArrayList<>();
        outs.add(Json.obj("name", "LA1", "expr", Logic.minimize(sv, la1, List.of())));
        outs.add(Json.obj("name", "LA0", "expr", Logic.minimize(sv, la0, List.of())));
        outs.add(Json.obj("name", "LB1", "expr", Logic.minimize(sv, lb1, List.of())));
        outs.add(Json.obj("name", "LB0", "expr", Logic.minimize(sv, lb0, List.of())));
        return Json.obj("encoding", List.of("S0=00", "S1=01", "S2=10", "S3=11"), "colors", List.of(COLOR_BITS), "table", rows,
                "nextS1", ns1, "nextS0", ns0, "outputs", outs, "vars", vars);
    }

    private static String back(String e) {
        return e.replace("A", "S1").replace("B", "S0").replace("C", "TA").replace("D", "TB");
    }

    public static Map<String, Object> door(List<String> seq) {
        String s = "CLOSED";
        List<Object> trace = new ArrayList<>();
        trace.add(Json.obj("t", 0, "input", null, "state", s));
        int t = 0;
        for (String in : seq) {
            String x = in.trim().toUpperCase();
            if (!List.of("NEITHER", "FRONT", "REAR", "BOTH").contains(x)) throw new IllegalArgumentException("Input must be NEITHER, FRONT, REAR or BOTH");
            if (s.equals("CLOSED")) s = x.equals("FRONT") ? "OPEN" : "CLOSED";
            else s = x.equals("NEITHER") ? "CLOSED" : "OPEN";
            t++;
            trace.add(Json.obj("t", t, "input", x, "state", s));
        }
        return Json.obj("trace", trace);
    }
}
