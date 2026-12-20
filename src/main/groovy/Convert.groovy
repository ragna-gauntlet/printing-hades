import groovy.transform.CompileStatic
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Turning text into numbers and back. Any arithmetic in here goes through the ALU.
 *
 * <pre>
 * file format   "0000 0000 0101 0000 0000 0000"   becomes   5000 (bani), and back
 * money text    "50.00" (lei)                     becomes   5000 (bani), and back
 * </pre>
 *
 * <p>Two facts used throughout this file:</p>
 * <ol>
 * <li>A balance is a whole number of bani, and 100 bani make 1 leu. 12.50 lei is 1250 bani.
 * No decimals and no floating point anywhere in the program.</li>
 * <li>BCD (binary-coded decimal) gives every decimal digit its own group of 4 bits. 1250 has the digits
 * 0 0 1 2 5 0, so it's written <code>0000 0000 0001 0010 0101 0000</code>. (Plain binary would be
 * <code>10011100010</code>.) BCD to binary means multiplying by 10 again and again, and going back means
 * dividing by 10 again and again. The brief bans the multiply and divide operators, so the ALU's MUL and
 * DIV do those steps.</li>
 * </ol>
 */
@CompileStatic
class Convert {
    /**
     * The character code of the digit 0 (ASCII). The digits 0 to 9 have codes 48 to 57, so a digit's value
     * is its code minus 48, like <code>c - '0'</code> in C.
     */
    static final int ZERO = 48;
    /** A balance is always stored as six BCD digits. */
    static final int BCD_DIGITS = 6;
    /** What I return when text isn't a number or is too big. Real results are never negative, so -1 is safe. */
    static final int NOT_A_NUMBER = -1;

    // An amount of money, as a regular expression:
    //   ([0-9]+)            group 1: one or more digits, the whole lei
    //   (\.([0-9]{1,2}))?   group 2, optional: a dot, then group 3: one or two digits, the bani
    // Matches 12, 12.5, 12.50 and 0.75. Doesn't match 12. or .5 or 1.234 or -5 or 1,50.
    // The backslash is doubled because Groovy strings use a backslash for their own escapes.
    private static final Pattern AMOUNT = Pattern.compile("([0-9]+)(\\.([0-9]{1,2}))?");

    // One or more digits and nothing else. [0-9] is one character from 0 to 9, + means one or more.
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");

    // Exactly four characters, each 0 or 1. [01] means 0 or 1, {4} means exactly four of them.
    private static final Pattern FOUR_BITS = Pattern.compile("[01]{4}");

    /**
     * The character code at a position, like <code>text[i]</code> in C.
     * In C a char is a small number. Groovy won't do arithmetic on a char, so this returns it as an int.
     */
    static int codeAt(String text, int index) {
        return (int) text.charAt(index);       // (int) is a cast, like in C
    }

    /**
     * True when the text is one or more digits and nothing else. An empty text isn't a number.
     * In C you'd loop over the characters and test each one with isdigit.
     */
    static boolean isDigits(String text) {
        return DIGITS.matcher(text).matches();
    }

    /**
     * Adds one digit to the end of a number: value times 10, plus the digit, both done by the ALU.
     * The digits 1, 2, 5, 0 become 1, then 12, then 125, then 1250.
     * Returns NOT_A_NUMBER if either step doesn't fit in 16 bits.
     */
    private static int appendDigit(int value, int digit) {
        AluResult times10 = Alu.execute(value, 10, Op.MUL);     // an AluResult is a status plus a value
        if (times10.status != Status.OK) {                      // times10.status calls the getter getStatus()
            return NOT_A_NUMBER;
        }
        AluResult sum = Alu.execute(times10.value, digit, Op.ADD);
        if (sum.status != Status.OK) {
            return NOT_A_NUMBER;
        }
        return sum.value;
    }

    /**
     * <code>"1250"</code> becomes 1250. Gives NOT_A_NUMBER for anything that isn't digits or is above 65535.
     * Used for page counts, amounts and balances.
     */
    static int digitsToNumber(String digits) {
        if (!isDigits(digits)) {
            return NOT_A_NUMBER;
        }
        int value = 0;
        for (int i = 0; i < digits.length(); i++) {
            // codeAt(digits, i) - ZERO is the value of the i-th digit, like digits[i] - '0' in C
            value = appendDigit(value, codeAt(digits, i) - ZERO);
            if (value == NOT_A_NUMBER) {
                return NOT_A_NUMBER;
            }
        }
        return value;
    }

    /**
     * BCD to binary: <code>"0000 0000 0101 0000 0000 0000"</code> becomes 5000.
     *
     * <p>Cut the text into its six groups, read each group of 4 bits as a digit from 0 to 9, and stick the
     * digits together with appendDigit:</p>
     * <pre>
     * digit   value times 10 plus digit
     * 0       0
     * 0       0
     * 1       1
     * 2       12
     * 5       125
     * 0       1250
     * </pre>
     * <p>A bad group, or a balance above 65535, throws a UserError. Cards.load catches it and reports it
     * with the line number.</p>
     */
    static int fromBcd(String text) {
        // trim removes spaces at both ends. split("\\s+") cuts the text at every run of spaces
        // (in a regular expression \s+ means one or more white-space characters).
        String[] groups = text.trim().split("\\s+");
        // There must be exactly six groups. throw leaves the method right away with an error.
        if (groups.length != BCD_DIGITS) {
            throw new UserError("the balance must be " + BCD_DIGITS + " groups of 4 bits");
        }
        int value = 0;
        for (String group : groups) {              // visits every element, like a loop over an array in C
            int digit = nibbleValue(group);
            // 4 bits can hold 0 to 15, but a decimal digit stops at 9. So 1010 to 1111 aren't valid BCD.
            if (digit > 9) {
                throw new UserError("invalid BCD digit " + group + ": it is " + digit + ", but a digit must be 0 to 9");
            }
            value = appendDigit(value, digit);
            if (value == NOT_A_NUMBER) {
                throw new UserError("the balance is above " + Alu.MAX + " bani");
            }
        }
        return value;
    }

    /**
     * Reads one group of four 0s and 1s as a binary number: <code>"0101"</code> becomes 5.
     *
     * <p>I build the number one bit at a time: shift what I have one place left, then put the next bit in.</p>
     * <pre>
     * start    0
     * read 0   (0 &lt;&lt; 1) | 0 = 0
     * read 1   (0 &lt;&lt; 1) | 1 = 1
     * read 0   (1 &lt;&lt; 1) | 0 = 2
     * read 1   (2 &lt;&lt; 1) | 1 = 5
     * </pre>
     */
    private static int nibbleValue(String group) {
        if (group.length() != 4) {
            throw new UserError("the balance must be " + BCD_DIGITS + " groups of 4 bits, found '" + group + "'");
        }
        if (!FOUR_BITS.matcher(group).matches()) {
            throw new UserError("'" + group + "' must contain only 0 and 1");
        }
        int digit = 0;
        for (int i = 0; i < 4; i++) {
            int bit = codeAt(group, i) - ZERO;             // the character 0 or 1 becomes the number 0 or 1
            digit = (digit << 1) | bit;
        }
        return digit;
    }

    /**
     * Binary to BCD: 5000 becomes <code>"0000 0000 0101 0000 0000 0000"</code>.
     *
     * <p>The ALU's DIV by 10 gives me two things at once: the value is the number without its last digit,
     * and the remainder is that last digit. Do it six times and the digits peel off from the right:</p>
     * <pre>
     * number   divided by 10   last digit
     * 1250     125             0
     * 125      12              5
     * 12       1               2
     * 1        0               1
     * 0        0               0
     * 0        0               0
     * </pre>
     * <p>Six turns is always enough. A balance is at most 65535, which has five digits, so the first group
     * is always 0000. This keeps the leading zeros when saving.</p>
     */
    static String toBcd(int value) {
        String[] groups = new String[BCD_DIGITS];          // an array of six strings
        int rest = value;
        for (int i = BCD_DIGITS - 1; i >= 0; i--) {         // fill from the last group to the first
            AluResult step = Alu.execute(rest, 10, Op.DIV);    // remainder is the last digit, value is the rest
            groups[i] = fourBits(step.remainder);
            rest = step.value;
        }
        return String.join(" ", groups);                   // the six groups with a space between them
    }

    /**
     * One digit as four bits: 5 becomes <code>"0101"</code>. Looks at bits 3, 2, 1 and 0, from the left.
     * <code>(digit &gt;&gt; bit) &amp; 1</code> is the value of one bit.
     */
    private static String fourBits(int digit) {
        String bits = "";
        for (int bit = 3; bit >= 0; bit--) {
            // condition ? "1" : "0" is the conditional operator, like in C
            bits = bits + (((digit >> bit) & 1) == 1 ? "1" : "0");
        }
        return bits;
    }

    /**
     * Bani to lei text: 1250 becomes <code>"12.50"</code>.
     * DIV by 100 gives the whole lei as the value and the leftover bani as the remainder.
     * padLeft adds a zero when the bani are a single digit, so 5 bani shows as 0.05, not 0.5.
     */
    static String lei(int bani) {
        AluResult split = Alu.execute(bani, 100, Op.DIV);      // value = whole lei, remainder = bani left over
        String cents = String.valueOf(split.remainder).padLeft(2, "0");
        return String.valueOf(split.value) + "." + cents;
    }

    /**
     * Reads an amount of money: <code>"12.50"</code> becomes 1250 bani.
     * Digits, then optionally a dot and one or two decimals.
     *
     * <p>The decimals are padded on the right to two digits and appended to the whole part. "12" and "50"
     * make "1250", which is the amount in bani, so no multiplication by 100 is needed.</p>
     * <pre>
     * "12"     "12" + "00"   1200
     * "12.5"   "12" + "50"   1250
     * "12.50"  "12" + "50"   1250
     * </pre>
     */
    static int parseAmount(String text) {
        Matcher m = AMOUNT.matcher(text);          // a Matcher applies the pattern to this text
        if (!m.matches()) {                        // matches() needs the whole text to fit the pattern
            throw new UserError("'" + text + "' is not an amount. Use a positive number with at most two decimals, like 12.50");
        }
        // m.group(1) is the whole lei, m.group(3) the decimals, or null when there was no dot
        String decimals = m.group(3) == null ? "" : m.group(3);
        int bani = digitsToNumber(m.group(1) + decimals.padRight(2, "0"));
        if (bani == NOT_A_NUMBER) {                // too many digits: above 65535 bani
            throw new UserError("'" + text + "' is above the limit of " + lei(Alu.MAX) + " lei");
        }
        return bani;
    }

    /** Reads a page count: <code>"3"</code> becomes 3. It has to be a whole number from 1 to 65535. */
    static int parsePages(String text) {
        int pages = digitsToNumber(text);
        if (pages == NOT_A_NUMBER || pages == 0) {
            throw new UserError("pages must be a whole number from 1 to " + Alu.MAX + ", found '" + text + "'");
        }
        return pages;
    }
}
