class DeadCode {
    int compute(int value) {
        if (false) {
            value = value * 2;
        }
        return value;
        value++;
    }
}
