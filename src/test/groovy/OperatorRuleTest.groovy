import groovy.io.FileType
import org.junit.jupiter.api.Test

// The brief forbids the multiplication, division and remainder operators anywhere in the program.
// This test reads every source file, blanks out comments and string literals, and fails when one of
// the three characters is left in the code. It is a text check, not a parser, which is enough here.
class OperatorRuleTest {
    // The three characters the brief forbids as operators. They only appear in this file inside strings and comments,
    // which the check ignores.
    static final List<String> FORBIDDEN = ["*", "/", "%"];

    // The source text with comments and string literals replaced by spaces. Newlines stay, so line numbers match.
    static String codeOnly(String text) {
        // code collects the characters that are real code.
        StringBuilder code = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            // end is where the piece that starts at i stops. For an ordinary character that is the next place.
            int end = i + 1;
            // skipped says whether this piece is a comment or a string. Those are replaced by spaces.
            boolean skipped = true;
            if (text.startsWith("//", i)) {
                // a line comment runs to the end of the line
                end = lineEnd(text, i);
            } else if (text.startsWith("/*", i)) {
                // a block comment runs to its closing marker
                end = blockCommentEnd(text, i);
            } else if (text.startsWith("\"", i) || text.startsWith("'", i)) {
                // a string starts with one of the two quote characters
                end = stringEnd(text, i);
            } else {
                // an ordinary character: keep it as code
                skipped = false;
            }
            String piece = text.substring(i, end);
            // A skipped piece becomes spaces, but its line breaks stay, so the line numbers in a report match the file.
            code.append(skipped ? piece.replaceAll("[^\n]", " ") : piece);
            i = end;
        }
        return code.toString();
    }

    // The position where the current line ends, or the end of the text.
    private static int lineEnd(String text, int start) {
        int end = text.indexOf("\n", start);
        return end < 0 ? text.length() : end;
    }

    // The position just after the closing marker of a block comment, or the end of the text.
    private static int blockCommentEnd(String text, int start) {
        int end = text.indexOf("*/", start + 2);
        return end < 0 ? text.length() : end + 2;
    }

    // Handles "...", '...', and the triple-quoted forms. A backslash skips the next character.
    private static int stringEnd(String text, int start) {
        // quote is the character that opened the string.
        String quote = text.substring(start, start + 1);
        // Three of the same in a row means a triple-quoted string, which also ends with three.
        if (text.startsWith(quote + quote + quote, start)) {
            quote = quote + quote + quote;
        }
        // i moves along the text until the closing quote is found.
        int i = start + quote.length();
        while (i < text.length() && !text.startsWith(quote, i)) {
            // A backslash escapes the next character, so both are skipped. Otherwise move on by one.
            i = text.substring(i, i + 1) == "\\" ? i + 2 : i + 1;
        }
        return Math.min(text.length(), i + quote.length());
    }

    // Reads every .groovy and .kt file under src, turns comments and strings into spaces, and reports the place of
    // every forbidden character that is left. found collects the reports and the assert at the end fails when it is not empty.
    @Test
    void noMultiplicationDivisionOrRemainderOperatorsInTheSource() {
        List<String> found = [];
        // eachFileRecurse calls the closure once for every file below the folder src. The closure is the block in braces.
        new File("src").eachFileRecurse(FileType.FILES) { File file ->
            if (file.name.endsWith(".groovy") || file.name.endsWith(".kt")) {
                String code = codeOnly(file.text);
                for (int i = 0; i < code.length(); i++) {
                    if (FORBIDDEN.contains(code.substring(i, i + 1))) {
                        found.add(file.path + ":" + (code.substring(0, i).count("\n") + 1));
                    }
                }
            }
        }
        assert found.isEmpty() : "forbidden operator characters at " + found;
    }

    // A check that can never fail proves nothing. This one feeds the scanner a text with one real multiplication,
    // one real division, and the same characters hidden in a comment, in a string and in a block comment.
    // Only the two real ones may be counted.
    @Test
    void theCheckSeesRealOperatorsButNotCommentsOrStrings() {
        String code = codeOnly("int a = b * c;  // x / y\nString s = \"p % q\"; /* u * v */ int d = e / f;");
        assert code.count("*") == 1;
        assert code.count("/") == 1;
        assert code.count("%") == 0;
    }
}
