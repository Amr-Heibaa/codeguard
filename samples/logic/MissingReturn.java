class MissingReturn {
    int sign(int value) {
        if (value > 0) {
            return 1;
        }
    }

    int complete(int value) {
        return value > 0 ? 1 : 0;
    }
}
