import org.junit.jupiter.api.Test

// The command line, end to end: arguments in, text out, cards.txt updated.
// The file to work on is given after --file, as on a real command line.
class MainTest {
    // Runs the command line with these arguments and returns what it printed. System.out is put back in the
    // finally block, so even a call that throws an error does not leave it swapped.
    private static String run(String... args) {
        PrintStream original = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        System.setOut(new PrintStream(buffer, true, "UTF-8"));
        try {
            Main.run(args);
        } finally {
            System.setOut(original);
        }
        return buffer.toString("UTF-8").trim();
    }

    // A fresh temporary cards file with the three sample cards, so tests cannot affect each other.
    private static String sampleFile() {
        return TestSupport.fileWith(
            "123456789015;0000 0000 0101 0000 0000 0000",
            "234567890129;0000 0000 0001 0010 0101 0000",
            "345678901231;0000 0000 0000 0000 0111 0101");
    }

    // A card can be named by its alias or by its 12-digit ID.
    @Test
    void balanceByAliasAndById() {
        String path = sampleFile();
        assert run("--file", path, "balance", "card2") == "Balance: 12.50 lei";
        assert run("--file", path, "balance", "345678901231") == "Balance: 0.75 lei";
    }

    // The command line saves after a command that changes data. Reading the file back shows it.
    @Test
    void aTopUpIsSavedToTheFile() {
        String path = sampleFile();
        assert run("--file", path, "topup", "card2", "2.50") == "Topped up 2.50 lei. New balance: 15.00 lei";
        assert Cards.load(path).cards.get(1).balance == 1500;
    }

    // Without --yes nothing is paid and the file is unchanged. With --yes the payment is made and saved.
    @Test
    void aPaymentNeedsYesAndIsSavedWhenGiven() {
        String path = sampleFile();
        assert TestSupport.errorOf { run("--file", path, "pay", "card2", "color", "3") } != null;
        assert Cards.load(path).cards.get(1).balance == 1250;
        run("--file", path, "pay", "card2", "color", "3", "--yes");
        assert Cards.load(path).cards.get(1).balance == 800;
    }

    // A refused command must not write the file: the text of the file is the same before and after.
    @Test
    void aFailedCommandLeavesTheFileAlone() {
        String path = sampleFile();
        String before = new File(path).text;
        assert TestSupport.errorOf { run("--file", path, "topup", "card1", "abc") } != null;
        assert new File(path).text == before;
    }

    // list prints the table. help prints the usage text and needs no cards file.
    @Test
    void listAndHelp() {
        String path = sampleFile();
        String table = run("--file", path, "list");
        assert table.contains("card1") && table.contains("50.00 lei") && table.contains("345678901231");
        assert run("help").contains("Usage:");
    }

    // A missing file, and --file with no path after it, are errors with a message.
    @Test
    void missingFileAndMissingPathAreReported() {
        assert TestSupport.errorOf { run("--file", "no-such-folder" + File.separator + "x.txt", "list") }.startsWith("cannot read");
        assert TestSupport.errorOf { run("--file") } != null;
    }
}
