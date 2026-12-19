package com.hossam.control;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns a stored signal ("p:PROTOCOL:addr:cmd" or "r:freq:d1,d2,...") into a
 * ConsumerIrManager pattern. Result: int[] { carrierHz, mark, space, mark, ... }.
 * Address/command semantics follow the Flipper Zero infrared library, which is
 * where the parsed codes come from.
 */
public final class IrEncoder {
    private IrEncoder() {}

    private static int rc5Toggle = 0;
    private static int rc6Toggle = 0;

    /** Builds a mark/space list, merging consecutive marks or spaces. */
    static final class P {
        final List<Integer> d = new ArrayList<>();
        boolean lastMark = false;
        void mark(int us) {
            if (us <= 0) return;
            if (!d.isEmpty() && lastMark) d.set(d.size() - 1, d.get(d.size() - 1) + us);
            else d.add(us);
            lastMark = true;
        }
        void space(int us) {
            if (us <= 0 || d.isEmpty()) return;
            if (!lastMark) d.set(d.size() - 1, d.get(d.size() - 1) + us);
            else d.add(us);
            lastMark = false;
        }
        int total() { int t = 0; for (int x : d) t += x; return t; }
        /** pads with a space so the frame lasts at least periodUs */
        void padTo(int startTotal, int periodUs, int minGap) {
            int len = total() - startTotal;
            space(Math.max(minGap, periodUs - len));
        }
    }

    public static int[] encode(String sig) {
        if (sig == null) return null;
        try {
            if (sig.startsWith("r:")) return raw(sig);
            if (sig.startsWith("p:")) return parsed(sig);
        } catch (RuntimeException e) {
            return null;
        }
        return null;
    }

    private static int[] raw(String sig) {
        int a = sig.indexOf(':', 2);
        int freq = Integer.parseInt(sig.substring(2, a));
        String[] parts = sig.substring(a + 1).split(",");
        P p = new P();
        for (int i = 0; i < parts.length; i++) {
            int v = Math.abs(Integer.parseInt(parts[i].trim()));
            if (i % 2 == 0) p.mark(v); else p.space(v);
        }
        if (p.lastMark) p.space(20000);
        return out(freq, p);
    }

    private static int[] parsed(String sig) {
        String[] s = sig.split(":");
        String proto = s[1];
        long addr = Long.parseLong(s[2], 16);
        long cmd = Long.parseLong(s[3], 16);
        P p = new P();
        switch (proto) {
            case "NEC": {
                int a = (int) (addr & 0xFF), c = (int) (cmd & 0xFF);
                long data = a | ((~a & 0xFFL) << 8) | ((long) c << 16) | ((~c & 0xFFL) << 24);
                pulseDistance(p, 9000, 4500, 560, 1690, 560, 560, data, 32, 0, 0);
                p.mark(560);
                p.padTo(0, 108000, 20000);
                return out(38000, p);
            }
            case "NECext": {
                long data = (addr & 0xFFFF) | ((cmd & 0xFFFF) << 16);
                pulseDistance(p, 9000, 4500, 560, 1690, 560, 560, data, 32, 0, 0);
                p.mark(560);
                p.padTo(0, 108000, 20000);
                return out(38000, p);
            }
            case "NEC42": {
                long d1 = (addr & 0x1FFF) | ((~addr & 0x1FFFL) << 13) | ((cmd & 0x3FL) << 26);
                long d2 = ((cmd & 0xC0L) >> 6) | ((~cmd & 0xFFL) << 2);
                pulseDistance(p, 9000, 4500, 560, 1690, 560, 560, d1, 32, 0, 0);
                pulseDistance(p, 0, 0, 560, 1690, 560, 560, d2, 10, 0, 0);
                p.mark(560);
                p.padTo(0, 108000, 20000);
                return out(38000, p);
            }
            case "NEC42ext": {
                long d1 = (addr & 0x3FFFFFFL) | ((cmd & 0x3FL) << 26);
                long d2 = (cmd & 0xFFC0L) >> 6;
                pulseDistance(p, 9000, 4500, 560, 1690, 560, 560, d1, 32, 0, 0);
                pulseDistance(p, 0, 0, 560, 1690, 560, 560, d2, 10, 0, 0);
                p.mark(560);
                p.padTo(0, 108000, 20000);
                return out(38000, p);
            }
            case "Samsung32": {
                int a = (int) (addr & 0xFF), c = (int) (cmd & 0xFF);
                long data = a | ((long) a << 8) | ((long) c << 16) | ((~c & 0xFFL) << 24);
                for (int r = 0; r < 2; r++) {
                    int st = p.total();
                    pulseDistance(p, 4500, 4500, 550, 1650, 550, 550, data, 32, 0, 0);
                    p.mark(550);
                    p.padTo(st, 108000, 20000);
                }
                return out(38000, p);
            }
            case "RC5":
            case "RC5X": {
                int t = rc5Toggle; rc5Toggle ^= 1;
                int c = (int) (cmd & 0x7F);
                int s2 = proto.equals("RC5") ? 1 : (((c >> 6) & 1) == 0 ? 1 : 0);
                long bits = 1; // S1
                bits = (bits << 1) | s2;
                bits = (bits << 1) | t;
                bits = (bits << 5) | (addr & 0x1F);
                bits = (bits << 6) | (c & 0x3F);
                for (int r = 0; r < 2; r++) {
                    int st = p.total();
                    for (int i = 13; i >= 0; i--) {
                        boolean one = ((bits >> i) & 1) == 1;
                        if (one) { p.space(889); p.mark(889); } else { p.mark(889); p.space(889); }
                    }
                    p.padTo(st, 113778, 10000);
                }
                return out(36000, p);
            }
            case "RC6": {
                int t = rc6Toggle; rc6Toggle ^= 1;
                for (int r = 0; r < 2; r++) {
                    int st = p.total();
                    p.mark(2666); p.space(889);
                    rc6bit(p, 1, 444);           // start bit
                    rc6bit(p, 0, 444); rc6bit(p, 0, 444); rc6bit(p, 0, 444); // mode 0
                    rc6bit(p, t, 888);           // trailer (double width)
                    for (int i = 7; i >= 0; i--) rc6bit(p, (int) ((addr >> i) & 1), 444);
                    for (int i = 7; i >= 0; i--) rc6bit(p, (int) ((cmd >> i) & 1), 444);
                    p.padTo(st, 107000, 10000);
                }
                return out(36000, p);
            }
            case "SIRC":
            case "SIRC15":
            case "SIRC20": {
                int nb = proto.equals("SIRC") ? 12 : proto.equals("SIRC15") ? 15 : 20;
                long amask = nb == 12 ? 0x1F : nb == 15 ? 0xFF : 0x1FFF;
                long data = (cmd & 0x7F) | ((addr & amask) << 7);
                for (int r = 0; r < 3; r++) {
                    int st = p.total();
                    p.mark(2400); p.space(600);
                    for (int i = 0; i < nb; i++) {
                        p.mark(((data >> i) & 1) == 1 ? 1200 : 600);
                        p.space(600);
                    }
                    p.padTo(st, 45000, 8000);
                }
                return out(40000, p);
            }
            case "Kaseikyo": {
                int id = (int) ((addr >> 24) & 3);
                int vendor = (int) ((addr >> 8) & 0xFFFF);
                int g1 = (int) ((addr >> 4) & 0xF), g2 = (int) (addr & 0xF);
                int c = (int) (cmd & 0xFFFF);
                int[] b = new int[6];
                b[0] = vendor & 0xFF;
                b[1] = (vendor >> 8) & 0xFF;
                int vp = b[0] ^ b[1];
                vp = (vp & 0xF) ^ (vp >> 4);
                b[2] = (vp & 0xF) | (g1 << 4);
                b[3] = (g2 & 0xF) | ((c & 0xF) << 4);
                b[4] = ((id << 6) | (c >> 4)) & 0xFF;
                b[5] = (b[2] ^ b[3] ^ b[4]) & 0xFF;
                for (int r = 0; r < 2; r++) {
                    int st = p.total();
                    p.mark(3456); p.space(1728);
                    for (int i = 0; i < 48; i++) {
                        int bit = (b[i / 8] >> (i % 8)) & 1;
                        p.mark(432); p.space(bit == 1 ? 1296 : 432);
                    }
                    p.mark(432);
                    p.padTo(st, 74000, 10000);
                }
                return out(37000, p);
            }
            case "RCA": {
                int a = (int) (addr & 0xF), c = (int) (cmd & 0xFF);
                long data = ((long) a << 20) | ((long) c << 12) | ((long) (~a & 0xF) << 8) | (~c & 0xFF);
                for (int r = 0; r < 2; r++) {
                    int st = p.total();
                    p.mark(4000); p.space(4000);
                    for (int i = 23; i >= 0; i--) {
                        p.mark(500); p.space(((data >> i) & 1) == 1 ? 2000 : 1000);
                    }
                    p.mark(500);
                    p.padTo(st, 64000, 8000);
                }
                return out(56000, p);
            }
            case "Pioneer": {
                int a = (int) (addr & 0xFF), c = (int) (cmd & 0xFF);
                long data = a | ((~a & 0xFFL) << 8) | ((long) c << 16) | ((~c & 0xFFL) << 24);
                for (int r = 0; r < 2; r++) {
                    pulseDistance(p, 8500, 4225, 500, 1500, 500, 500, data, 32, 0, 0);
                    p.mark(500);
                    p.space(26000);
                }
                return out(40000, p);
            }
            default:
                return null;
        }
    }

    private static void rc6bit(P p, int bit, int t) {
        if (bit == 1) { p.mark(t); p.space(t); } else { p.space(t); p.mark(t); }
    }

    /** LSB-first pulse-distance encoding. */
    private static void pulseDistance(P p, int hm, int hs, int om, int os, int zm, int zs,
                                      long data, int nbits, int fm, int fs) {
        p.mark(hm);
        p.space(hs);
        for (int i = 0; i < nbits; i++) {
            if (((data >> i) & 1) == 1) { p.mark(om); p.space(os); }
            else { p.mark(zm); p.space(zs); }
        }
        p.mark(fm);
        p.space(fs);
    }

    private static int[] out(int freq, P p) {
        if (p.d.isEmpty()) return null;
        int[] r = new int[p.d.size() + 1];
        r[0] = freq;
        for (int i = 0; i < p.d.size(); i++) r[i + 1] = p.d.get(i);
        return r;
    }
}
