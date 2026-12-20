// Small helpers shared by the tests.
//
// The tests run as plain (dynamic) Groovy, so they are shorter than the program code. A Closure is a block of code
// that can be passed to a method, like a function pointer in C. Writing { ... } after a call creates one.
class TestSupport {
    // Runs the code and returns the message of the UserError it throws, or null when nothing was thrown.
    // That lets a test say 'this must be refused' and look at the message. The code to try is passed in as a
    // closure. A test can check != null for 'was refused' and == null for 'was accepted'.
    static String errorOf(Closure action) {
        try {
            action.call();
        } catch (UserError e) {
            return e.getMessage();
        }
        return null;
    }

    // A temporary file that holds the given lines. Returns its path. String... lines means any number of Strings.
    // deleteOnExit removes the file when the tests end, so nothing is left behind.
    static String fileWith(String... lines) {
        File file = File.createTempFile("cards", ".txt");
        file.deleteOnExit();
        file.write(String.join("\n", lines));
        return file.getPath();
    }

    // The three sample cards from the brief: 50.00, 12.50 and 0.75 lei. Their aliases are card1, card2 and card3.
    static List<Card> sampleCards() {
        return [new Card("123456789015", 5000), new Card("234567890129", 1250), new Card("345678901231", 75)];
    }
}
