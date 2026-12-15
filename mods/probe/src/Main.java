import java.lang.reflect.Method;
import java.util.LinkedHashSet;

public class Main {
    static Method b;

    static int call(int kind, String s) {
        try {
            return (Integer) b.invoke(null, kind, s);
        } catch (Throwable t) {
            return -9999;
        }
    }

    public static void main(String[] args) throws Exception {
        String lib = args.length > 0 ? args[0] : "/data/local/tmp/libcr_core.so";
        System.out.println("loading " + lib);
        System.load(lib);
        System.out.println("loaded. Rt class = " + Class.forName("o.Rt"));
        try {
            Method a = Class.forName("o.Rt").getDeclaredMethod("a", int.class);
            for (int i = 0; i < 8; i++) {
                try { System.out.println("a(" + i + ")=" + a.invoke(null, i)); }
                catch (Throwable t) { System.out.println("a(" + i + ") ERR " + t); }
            }
        } catch (Throwable t) { System.out.println("a ERR " + t); }
        b = Class.forName("o.Rt").getDeclaredMethod("b", int.class, String.class);

        System.out.println("== kind 0: all 2-letter codes (non-zero only) ==");
        for (char x = 'A'; x <= 'Z'; x++) {
            for (char y = 'A'; y <= 'Z'; y++) {
                String s = "" + x + y;
                int r = call(0, s);
                if (r != 0) System.out.println("b(0," + s + ")=" + r);
            }
        }
        System.out.println("== kind 0: misc ==");
        String[] misc = {"cn", "jp", "日本", "JPN", "", " AA", "AA ", "00"};
        for (String s : misc) System.out.println("b(0," + s + ")=" + call(0, s));

        System.out.println("== kind 1: all 000..999 ==");
        for (int i = 0; i < 1000; i++) {
            String s = String.format("%03d", i);
            int r = call(1, s);
            if (r != 0) System.out.println("b(1," + s + ")=" + r);
        }
        System.out.println("== kind 1: misc ==");
        for (String s : new String[]{"440", "44", "460", "46000", "jp", ""}) System.out.println("b(1," + s + ")=" + call(1, s));

        System.out.println("== kind 5: misc ==");
        for (String s : new String[]{"JP", "440", "CN", "HK", "MO", "US", ""}) System.out.println("b(5," + s + ")=" + call(5, s));

        System.out.println("== kind 2: apk paths ==");
        for (String s : new String[]{"/data/app/x/base.apk", "/data/local/tmp/libcr_core.so", ""}) System.out.println("b(2," + s + ")=" + call(2, s));

        System.out.println("== kind 3,4: misc ==");
        for (int k : new int[]{3, 4, 6, 7}) {
            for (String s : new String[]{"JP", "440", "CN"}) System.out.println("b(" + k + "," + s + ")=" + call(k, s));
        }
    }
}
