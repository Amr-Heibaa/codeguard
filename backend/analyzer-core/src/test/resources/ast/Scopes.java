import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

public class Scopes {
    private int x = 1;

    int shadowedByParameter(int x) {
        return x;
    }

    int readsField() {
        return x;
    }

    long shadowedByLocal() {
        long w = 0L, x = 2L;
        return x;
    }

    void siblingBlocks() {
        {
            int y = 1;
            System.out.println(y);
        }
        {
            String y = "two";
            System.out.println(y);
        }
    }

    IntUnaryOperator lambdaShadowsField() {
        return (int x) -> x + 1;
    }

    int usesJdk() {
        List<String> names = new ArrayList<>();
        return names.size();
    }
}
