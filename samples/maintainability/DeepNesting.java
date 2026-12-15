class DeepNesting {
    int countLargeEven(int[][] rows, boolean enabled) {
        int count = 0;
        if (enabled) {
            for (int[] row : rows) {
                for (int value : row) {
                    if (value > 10 && value % 2 == 0) {
                        count++;
                    }
                }
            }
        }
        return count;
    }
}
