class DuplicateCode {
    int sumOfPositives(int[] values) {
        int total = 0;
        for (int value : values) {
            if (value > 0) {
                total += value;
            }
        }
        return total;
    }

    // Same tokens as above; only the method name, comments and spacing differ.
    int addPositives(int[] values) {
        int total = 0; // running sum
        for (int value : values) {
            if (value > 0) { total += value; }
        }
        return total;
    }
}
