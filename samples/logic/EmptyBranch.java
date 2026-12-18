class EmptyBranch {
    void sample(boolean flag) {
        if (flag) {
        }

        if (flag) {
            System.out.println("populated");
        } else {
            // only a comment
        }

        if (flag) {
            System.out.println("populated");
        } else if (!flag) {
            ;
        } else {
            System.out.println("populated");
        }
    }
}
