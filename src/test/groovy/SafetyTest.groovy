import org.junit.jupiter.api.Test

// SafetyTest.groovy: a cards.txt could hide terminal control codes in a line, and that line ends up in an
// error message. These tests check that the codes never reach the screen.
class SafetyTest {
    // A cards.txt line with an escape sequence in it. The ESC character must not reach the screen.
    @Test
    void controlCharactersInMessagesAreReplaced() {
        String message = new UserError("bad \u001B]0;evil\u0007 text\n").getMessage();
        assert message == "bad ?]0;evil? text?";
    }

    // The same through the real loading code: the rejected line is reported without its control characters.
    @Test
    void aHostileCardsFileCannotSendEscapeSequences() {
        File file = File.createTempFile("cards", ".txt");
        file.deleteOnExit();
        file.write("123456789015;0000 0000 0101 0000 0000 \u001B[2J\n", "UTF-8");
        Cards.Loaded loaded = Cards.load(file.path);
        assert loaded.cards.isEmpty();
        assert loaded.problems.size() == 1;
        assert !loaded.problems.get(0).contains("\u001B");
    }
}
