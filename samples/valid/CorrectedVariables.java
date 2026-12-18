/** Synthetic sample: the variable patterns of samples/variables written correctly. */
public class CorrectedVariables {
    /** Uses every variable, initializes before reading and converts safely. */
    public long combine(int base, boolean flag) {
        int bonus = 2;
        int result = 0;
        if (flag) {
            result = 1;
        }
        long widened = base;
        return widened + bonus + result;
    }
}
