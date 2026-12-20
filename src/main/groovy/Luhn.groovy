import groovy.transform.CompileStatic

/**
 * The Luhn check: tests that a card ID is plausible.
 *
 * <p>The last digit of every ID is a check digit. Luhn catches every single wrong digit and almost every
 * swap of two neighbouring digits, so most typos get rejected before the ID is ever used. It runs when
 * cards.txt is loaded and when a new card is added (through Cards.checkId).</p>
 */
@CompileStatic
class Luhn {
    /**
     * True when the ID passes the Luhn check.
     *
     * <p>Start at the rightmost digit and walk left. Double every second digit (if the double is above 9,
     * subtract 9), and add everything up. The ID is valid when the total ends in 0.</p>
     *
     * <p>Subtracting 9 gives the sum of the double's two digits: 14 becomes 5, which is 1 + 4.</p>
     *
     * <p>For <code>123456789015</code>, counting positions from the right starting at 0:</p>
     * <pre>
     * position   digit   doubled?          used   running sum
     * 0          5       no                5      5
     * 1          1       yes (2)           2      7
     * 2          0       no                0      7
     * 3          9       yes (18), minus 9 9      16
     * 4          8       no                8      24
     * 5          7       yes (14), minus 9 5      29
     * 6          6       no                6      35
     * 7          5       yes (10), minus 9 1      36
     * 8          4       no                4      40
     * 9          3       yes (6)           6      46
     * 10         2       no                2      48
     * 11         1       yes (2)           2      50
     * </pre>
     * <p>50 ends in 0, so the ID is valid. The text must already be digits only: Cards.checkId checks the
     * length and the characters before calling this.</p>
     */
    static boolean isValid(String id) {
        int sum = 0;
        for (int i = 0; i < id.length(); i++) {
            // i counts from the right, so i = 0 is the last digit. id.length() - 1 - i is the same spot
            // counted from the left, which is what codeAt needs. Taking away the code of the digit 0
            // leaves the digit's value, like c - '0' in C.
            int digit = Convert.codeAt(id, id.length() - 1 - i) - Convert.ZERO;
            // (i & 1) == 1 is true for i = 1, 3, 5 and so on: every second digit from the right.
            if ((i & 1) == 1) {
                digit = digit + digit;           // doubling as an addition, because the brief bans the multiply operator
                if (digit > 9) {
                    digit = digit - 9;
                }
            }
            sum = sum + digit;
        }
        // "Ends in 0" means no remainder after dividing by 10. The remainder comes from the ALU's DIV,
        // because the brief bans the remainder operator too.
        return Alu.execute(sum, 10, Op.DIV).remainder == 0;
    }
}
