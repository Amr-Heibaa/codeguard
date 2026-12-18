class InfiniteLoop {
    int count(int limit) {
        int total = 0;
        while (true) {
            total++;
        }
    }

    int wait(int limit) {
        int done = 0;
        while (done < limit) {
            System.out.println("waiting");
        }
        return done;
    }

    int bounded(int limit) {
        int total = 0;
        while (true) {
            if (total >= limit) {
                break;
            }
            total++;
        }
        return total;
    }
}
