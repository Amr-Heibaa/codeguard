import java.io.StringReader;
import java.util.List;
import java.util.function.Supplier;

public class UnusedVariables {
    private int neverReadField = 1;

    int unusedLocal() {
        int unused = 5;
        return 0;
    }

    int readLocal() {
        int used = 5;
        return used;
    }

    void writeOnly() {
        int written = 1;
        written = 2;
    }

    int compoundAssignmentReads() {
        int total = 0;
        total += 3;
        return 1;
    }

    void incrementReads() {
        int counter = 0;
        counter++;
    }

    int shadowing() {
        int outer = 1;
        {
            int inner = 2;
            System.out.println(inner);
        }
        {
            int inner = 3;
        }
        return outer;
    }

    void unusedParameter(int ignoredParameter) {
    }

    Supplier<Integer> capturedByLambda() {
        int captured = 7;
        return () -> captured;
    }

    void lambdaParameterIsNotReported() {
        Runnable r = () -> {};
        r.run();
    }

    int forLoop(List<String> items) {
        int count = 0;
        for (String item : items) {
            count++;
        }
        for (int i = 0, unusedIndex = 0; i < 3; i++) {
            count++;
        }
        return count;
    }

    void tryWithResources() throws Exception {
        try (StringReader reader = new StringReader("x")) {
        }
    }

    void multipleDeclarators() {
        int a = 1, b = 2;
        System.out.println(a);
    }

    void anonymousClassReads() {
        String message = "hi";
        Runnable r = new Runnable() {
            @Override
            public void run() {
                System.out.println(message);
            }
        };
        r.run();
    }

    void unresolvedNameIsNotGuessed() {
        int maybe = 1;
        maybe = Unknown.call(maybe);
    }
}
