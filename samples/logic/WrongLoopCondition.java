class WrongLoopCondition {
    int sumUp(int[] values) {
        int sum = 0;
        for (int i = 0; i < values.length; i--) {
            sum += values[i];
        }
        for (int i = values.length - 1; i >= 0; i++) {
            sum += values[i];
        }
        for (int i = 0; i < values.length; i++) {
            sum += values[i];
        }
        return sum;
    }
}
