package com.legendcinema.client;

/** Small maths for timing: b is always the beat we are at. */
final class K {
    private K() {}
    static final double TAU = Math.PI * 2, D = Math.PI / 180;
    static double clamp(double x) { return x < 0 ? 0 : x > 1 ? 1 : x; }
    /** 0 before a, 1 after b, straight between */
    static double ramp(double a, double b, double x) { return clamp((x - a) / (b - a)); }
    /** 0 before a, 1 after b, soft at both ends */
    static double ease(double a, double b, double x) { double t = ramp(a, b, x); return t * t * (3 - 2 * t); }
    static double in(double a, double b, double x) { double t = ramp(a, b, x); return t * t * t; }
    static double out(double a, double b, double x) { double t = 1 - ramp(a, b, x); return 1 - t * t * t; }
    /** goes past its goal and settles */
    static double pop(double a, double b, double x) { double t = ramp(a, b, x); if (t <= 0) return 0; if (t >= 1) return 1; double c = 1.9; return 1 + (c + 1) * Math.pow(t - 1, 3) + c * Math.pow(t - 1, 2); }
    static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    /** 1 at beat a, dying away over len beats, 0 before */
    static double hit(double a, double len, double b) { return b < a ? 0 : Math.exp(-(b - a) / len * 3); }
    /** 1 on every beat, dying away */
    static double beat(double b) { double f = b - Math.floor(b); return Math.exp(-f * 5); }
    static double hash(double n) { double s = Math.sin(n * 127.1 + 311.7) * 43758.5453; return s - Math.floor(s); }
    static double wob(double t, double seed) { return Math.sin(t * 1.3 + seed) * .5 + Math.sin(t * 2.17 + seed * 1.7) * .3 + Math.sin(t * 3.9 + seed * 2.3) * .2; }
    /** a smooth path: rows of {beat, values...} */
    static double[] path(double b, double[]... r) {
        int n = r.length, w = r[0].length - 1; double[] o = new double[w]; if (b <= r[0][0] || n == 1) { System.arraycopy(r[0], 1, o, 0, w); return o; } if (b >= r[n - 1][0]) { System.arraycopy(r[n - 1], 1, o, 0, w); return o; }
        int i = 0; while (b > r[i + 1][0]) i++; double[] p1 = r[i], p2 = r[i + 1], p0 = i > 0 ? r[i - 1] : null, p3 = i + 2 < n ? r[i + 2] : null; double h = p2[0] - p1[0], t = (b - p1[0]) / h, t2 = t * t, t3 = t2 * t;
        for (int k = 1; k <= w; k++) { double m1 = p0 == null ? 0 : (p2[k] - p0[k]) / (p2[0] - p0[0]) * h, m2 = p3 == null ? 0 : (p3[k] - p1[k]) / (p3[0] - p1[0]) * h; o[k - 1] = (2 * t3 - 3 * t2 + 1) * p1[k] + (t3 - 2 * t2 + t) * m1 + (-2 * t3 + 3 * t2) * p2[k] + (t3 - t2) * m2; }
        return o;
    }
}
