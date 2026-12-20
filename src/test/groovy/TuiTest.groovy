import org.junit.jupiter.api.Test

// The interactive menu, driven by a list of keystrokes. Every script ends by leaving the menu normally.
// A key line is what the user would type followed by Enter. The menu reads them from System.in, which the test replaces.
class TuiTest {
    // The three sample cards from the brief, as the text of a cards file.
    private static final String CARDS =
        "123456789015;0000 0000 0101 0000 0000 0000\n" +
        "234567890129;0000 0000 0001 0010 0101 0000\n" +
        "345678901231;0000 0000 0000 0000 0111 0101";

    // A fresh temporary cards file for every test.
    private static String newFile() {
        return TestSupport.fileWith(CARDS);
    }

    // Types the keys into the menu and returns everything it printed.
    // System.in is replaced by the keys, one per line. System.out is replaced by a buffer that collects the screen text,
    // ANSI codes included. Both are put back in the finally block. Every script of keys must end the menu normally:
    // if the input ran out, the menu would call System.exit and the whole test run would stop.
    private static String session(String path, String... keys) {
        InputStream originalIn = System.in;
        PrintStream originalOut = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        System.setIn(new ByteArrayInputStream((String.join("\n", keys) + "\n").getBytes("UTF-8")));
        System.setOut(new PrintStream(buffer, true, "UTF-8"));
        try {
            Cards.Loaded loaded = Cards.load(path);
            new Tui(path, loaded.cards).run(loaded.problems);
        } finally {
            System.setIn(originalIn);
            System.setOut(originalOut);
        }
        return buffer.toString("UTF-8");
    }

    // Loads the file again and returns the balance of one card: what was really saved.
    private static int balanceOnDisk(String path, int index) {
        return Cards.load(path).cards.get(index).balance;
    }

    // Brief: cancelled payment. Answering n leaves the balance alone, and nothing is unsaved, so leaving asks no question.
    @Test
    void aCancelledPaymentChangesNothing() {
        String path = newFile();
        // select card2, pay for 3 color pages, answer n, back, exit
        String screen = session(path, "2", "card2", "5", "color", "3", "n", "0", "0");
        assert screen.contains("Payment cancelled");
        assert balanceOnDisk(path, 1) == 1250;
        assert !screen.contains("Unsaved changes. Save");        // nothing changed, so leaving asks nothing
    }

    // Brief: save and reload, through the menu. A payment makes the data unsaved, so leaving asks, and s saves it.
    @Test
    void aConfirmedPaymentIsSavedWhenLeaving() {
        String path = newFile();
        // pay 4.50 for 3 color pages, back, exit, answer s (save)
        String screen = session(path, "2", "card2", "5", "color", "3", "y", "0", "0", "s");
        assert screen.contains("Paid 4.50 lei for 3 color pages.");        // long messages wrap, so check it in two parts
        assert screen.contains("8.00 lei");
        assert screen.contains("Unsaved changes. Save, discard or cancel");
        assert balanceOnDisk(path, 1) == 800;
    }

    // The exit question: c stays in the menu, d leaves without saving. The file keeps the old balance.
    @Test
    void discardingLeavesTheFileAsItWas() {
        String path = newFile();
        // top up 1.00, back, exit and answer c (cancel, stays in the menu), exit again and answer d (discard)
        String screen = session(path, "2", "card2", "2", "1.00", "0", "0", "c", "0", "d");
        assert screen.contains("Topped up 1.00 lei. New balance: 13.50 lei");
        assert balanceOnDisk(path, 1) == 1250;
    }

    // Option 4 saves. After that nothing is unsaved, so leaving asks no question.
    @Test
    void saveFromTheMainMenu() {
        String path = newFile();
        String screen = session(path, "2", "card1", "2", "2.50", "0", "4", "0");     // after saving, exiting asks nothing
        assert screen.contains("Saved 3 cards");
        assert balanceOnDisk(path, 0) == 5250;
        assert !screen.contains("Unsaved changes. Save");
    }

    // Brief: reject invalid input in the menu. Each bad answer gives an Error message and the balance stays 5000.
    @Test
    void badInputShowsAnErrorAndChangesNothing() {
        String path = newFile();
        // an unknown menu option, an invalid amount, a page count over the limit, an unknown card
        String screen = session(path, "9", "2", "card9", "2", "card1", "2", "abc", "3", "color", "70000", "0", "0");
        assert screen.contains("is not an option");
        assert screen.contains("No card matches 'card9'");
        assert screen.contains("is not an amount");
        assert screen.contains("Pages must be a whole number");
        assert balanceOnDisk(path, 0) == 5000;
    }

    // Brief: add a card in the menu: a valid ID is added, a wrong Luhn digit and a duplicate are refused.
    @Test
    void addingACardFromTheMenu() {
        String path = newFile();
        String screen = session(path, "3", "789012345672", "3", "123456789016", "3", "123456789015", "4", "0");
        assert screen.contains("Added card 789012345672 as card4");
        assert screen.contains("Luhn check");
        assert screen.contains("already exists");
        assert Cards.load(path).cards.size() == 4;
    }

    // Records skipped while loading are listed on the first screen, with their line numbers.
    @Test
    void skippedRecordsAreShownOnTheFirstScreen() {
        String path = TestSupport.fileWith(CARDS, "123456789016;0000 0000 0101 0000 0000 0000");
        String screen = session(path, "0");
        assert screen.contains("Skipped 1 invalid record");
        assert screen.contains("Line 4:");
    }
}
