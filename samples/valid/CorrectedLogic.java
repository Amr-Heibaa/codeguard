/** Synthetic sample: the logic patterns of samples/logic written correctly. */
public class CorrectedLogic {
    /** Compares, loops and divides without logic defects. */
    public int compute(String answer, int[] values, int limit) {
        int sum = 0;
        if (answer.equals("yes")) {
            sum++;
        } else {
            sum--;
        }
        for (int i = 0; i < values.length; i++) {
            sum += values[i];
        }
        for (int i = values.length - 1; i >= 0; i--) {
            sum -= values[i];
        }
        int waited = 0;
        while (waited < limit) {
            waited++;
        }
        while (true) {
            if (sum >= limit) {
                break;
            }
            sum++;
        }
        int divisor = values.length > 0 ? values.length : 1;
        return sum / divisor + waited;
    }
}
