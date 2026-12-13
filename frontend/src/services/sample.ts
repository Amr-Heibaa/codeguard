// Synthetic sample (FR-007): a small class with a few deliberate, supported defects
// (unused and write-only variables, an empty branch, a constant zero divisor, too many parameters).
export const SAMPLE_FILE_NAME = 'Sample.java'

export const SAMPLE_SOURCE = `public class Sample {

    public int average(int[] values) {
        int unused = 0;
        int total = 0;
        for (int value : values) {
            total += value;
        }
        if (values.length == 0) {
        }
        return total / values.length;
    }

    public int ratio(int a) {
        int lastResult = 0;
        lastResult = a;
        return a / 0;
    }

    public String describe(String name, int age, String city, String country, String job, boolean active) {
        return name + " " + age + " " + city + " " + country + " " + job + " " + active;
    }
}
`
