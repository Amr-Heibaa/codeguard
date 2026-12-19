class DivisionByZero {
    static final int NO_ITEMS = 0;

    int average(int total, double weight) {
        int perItem = total / NO_ITEMS;
        int rest = total % 0;
        double ratio = weight / 0;
        return perItem + rest + (int) ratio + total / 2;
    }
}
