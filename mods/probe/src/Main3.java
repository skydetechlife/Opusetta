import java.lang.reflect.Method;

public class Main3 {
    public static void main(String[] args) throws Exception {
        System.load(args.length > 0 ? args[0] : "/data/local/tmp/libcr_core.so");
        Method a = Class.forName("o.Rt").getDeclaredMethod("a", int.class);
        for (int i = 41; i <= 80; i++) {
            try { System.out.println("a(" + i + ")=" + a.invoke(null, i)); }
            catch (Throwable t) { System.out.println("a(" + i + ") ERR " + t); }
        }
    }
}
