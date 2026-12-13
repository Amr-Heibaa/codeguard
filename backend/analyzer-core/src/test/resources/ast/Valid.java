import java.util.List;
import java.util.*;
import static java.lang.Math.max;
import static java.util.Map.*;

public class Valid {
    record Point(int x, int y) {}

    sealed interface Shape permits Circle, Square {}
    record Circle(double r) implements Shape {}
    record Square(double side) implements Shape {}

    static double area(Shape s) {
        return switch (s) {
            case Circle c -> Math.PI * c.r() * c.r();
            case Square q -> q.side() * q.side();
        };
    }

    static String describe(Object o) {
        if (o instanceof Point(int x, int y)) {
            return x + "," + y;
        }
        var text = """
                text block
                """;
        return List.of(text).get(0);
    }
}
