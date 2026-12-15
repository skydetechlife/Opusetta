import java.lang.reflect.Method;

public class Main2 {
    static int sum(String s) {
        int t = 0; for (int i = 0; i < s.length(); i++) t += s.charAt(i); return t;
    }
    public static void main(String[] args) throws Exception {
        String lib = args.length > 0 ? args[0] : "/data/local/tmp/libcr_core.so";
        System.load(lib);
        Class<?> c = Class.forName("o.Rt");
        Method b = c.getDeclaredMethod("b", int.class, String.class);
        Method a = c.getDeclaredMethod("a", int.class);
        System.out.println("== a(i) 0..40 ==");
        for (int i = 0; i <= 40; i++) {
            try { System.out.println("a(" + i + ")=" + a.invoke(null, i)); }
            catch (Throwable t) { System.out.println("a(" + i + ") ERR " + t); }
        }
        String[] ss = {"", "A", "B", "AA", "AB", "BA", "BB", "AAA", "AAB", "ABA", "BAA", "ABAB",
            "0", "1", "7", "9", "00", "01", "10", "11", "000", "001", "010", "100", "011", "110",
            "440", "441", "460", "461", "310", "311", "JP", "JPN", "US", "CN", "HK", "MO", "GB", "ZZ",
            "Z", "ZZZ", "ZZZZ", "AAAA", "AAAAA", "ABCDE", "abc", "123", "12", "1a", "a1"};
        System.out.println("== b(0,s) ==");
        for (String s : ss) System.out.println("b0[" + s + "] sum=" + sum(s) + " len=" + s.length() + " -> " + b.invoke(null, 0, s));
        System.out.println("== b(1,s) ==");
        for (String s : ss) System.out.println("b1[" + s + "] sum=" + sum(s) + " len=" + s.length() + " -> " + b.invoke(null, 1, s));
        for (int k = 0; k <= 9; k++) {
            System.out.println("b(" + k + ",\"JP\")=" + b.invoke(null, k, "JP"));
        }
    }
}
