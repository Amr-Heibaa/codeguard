class IncorrectCondition {
    boolean check(String answer, boolean ready, int count) {
        if (answer == "yes") {
            return true;
        }
        if (count == count) {
            count++;
        }
        if (ready = false) {
            return false;
        }
        return answer.equals("no") && count > 0;
    }
}
