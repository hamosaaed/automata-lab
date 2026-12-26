package toc;

import java.util.*;

public final class Pattern {
    private Pattern() {}

    public static Fa build(String kind, String word, String extra, boolean other) {
        if (word.isEmpty()) throw new IllegalArgumentException("Pattern word must not be empty");
        int[] w = word.codePoints().toArray();
        int n = w.length;
        List<String> sigma = new ArrayList<>();
        for (int c : w) {
            String s = new String(Character.toChars(c));
            if (!sigma.contains(s)) sigma.add(s);
        }
        if (extra != null) for (int c : extra.codePoints().toArray()) {
            String s = new String(Character.toChars(c));
            if (!Character.isWhitespace(c) && c != ',' && !sigma.contains(s)) sigma.add(s);
        }
        Fa f = new Fa();
        for (String s : sigma) f.addSymbol(s);
        f.other = other;
        List<String> syms = f.symbols();
        for (int i = 0; i <= n; i++) f.addState("q" + i);
        f.start = "q0";
        f.accept.add("q" + n);
        switch (kind) {
            case "exact":
            case "starts": {
                f.addState("R");
                for (int i = 0; i <= n; i++)
                    for (String a : syms) {
                        String t;
                        if (i < n) t = a.equals(new String(Character.toChars(w[i]))) ? "q" + (i + 1) : "R";
                        else t = kind.equals("starts") ? "q" + n : "R";
                        f.add("q" + i, a, t);
                    }
                for (String a : syms) f.add("R", a, "R");
                break;
            }
            case "contains":
            case "ends": {
                for (int i = 0; i <= n; i++)
                    for (String a : syms) {
                        if (i == n && kind.equals("contains")) { f.add("q" + i, a, "q" + n); continue; }
                        f.add("q" + i, a, "q" + next(w, i, a));
                    }
                break;
            }
            default:
                throw new IllegalArgumentException("Unknown pattern kind: " + kind);
        }
        return f;
    }

    private static int next(int[] w, int state, String a) {
        int n = w.length;
        int[] pre = new int[state + 1];
        for (int i = 0; i < state; i++) pre[i] = w[i];
        int[] cur = Arrays.copyOf(pre, state + 1);
        if (a.equals(Fa.OTHER)) return 0;
        cur[state] = a.codePointAt(0);
        for (int len = Math.min(state + 1, n); len >= 0; len--) {
            boolean ok = true;
            for (int i = 0; i < len; i++) if (cur[state + 1 - len + i] != w[i]) { ok = false; break; }
            if (ok) return len;
        }
        return 0;
    }

    public static Fa modk(int k, String symbolsText) {
        if (k < 1 || k > 30) throw new IllegalArgumentException("k must be 1..30");
        Fa f = new Fa();
        f.other = false;
        f.addState("q0");
        for (int i = 0; i < k; i++) f.addState("q" + i);
        f.start = "q0";
        f.accept.add("q0");
        for (String s : Discrete.items(symbolsText.isEmpty() ? "0,1" : symbolsText)) f.addSymbol(s);
        for (int i = 0; i < k; i++) f.add("q" + i, "1", "q" + ((i + 1) % k));
        for (int i = 0; i < k; i++) f.add("q" + i, "0", "q" + i);
        return f;
    }
}
