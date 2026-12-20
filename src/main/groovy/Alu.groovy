import groovy.transform.CompileStatic

/**
 * The ALU (arithmetic logic unit). Every calculation on a balance goes through here.
 *
 * <p>If you know C: a class with only static methods works like a C module. <code>Alu.execute(a, b, op)</code>
 * is a function call, the same as <code>alu_execute(a, b, op)</code> would be. <code>Op</code>,
 * <code>Status</code> and <code>AluResult</code> live in Types.kt: the first two are enums, and
 * <code>AluResult</code> is like a struct the function hands back.</p>
 *
 * <p>Register widths (the brief wants these written down):</p>
 * <pre>
 * a, b, value, remainder   16-bit unsigned, 0 to 65535, kept in an int
 * ADD                      the sum is worked out in a long, so 65535 + 65535 shows up as OVERFLOW
 * MUL                      multiplicand and product are longs, so the full 32-bit product fits
 * DIV                      the remainder is an int: it needs 17 bits, plus a sign for the trial subtraction
 * </pre>
 *
 * <p>An int is 32 bits and a long is 64, both signed, like in Java and most C compilers.
 * The wider type keeps the bits above 16, so an overflow can be detected. Casting a too-big result
 * straight back to an int would cut those bits off and hide the overflow.</p>
 *
 * <p>I made the ALU never throw an error. If something goes wrong it says so in the <code>status</code> of
 * the result, and the caller decides what to do (Commands turns a bad status into a message for the user).
 * That keeps the ALU close to real hardware, which sets flags instead of stopping.</p>
 *
 * <p><code>@CompileStatic</code> turns off Groovy's dynamic typing for this class, so the compiler checks
 * every type like a C compiler would, and an int really stays an int.</p>
 */
@CompileStatic
class Alu {
    /** The biggest 16-bit unsigned number, 2 to the power 16 minus 1. Like a #define in C. */
    static final int MAX = 65535;

    /**
     * The one way into the ALU: two operands and the operation to do.
     * In C this would be <code>AluResult alu_execute(int a, int b, Op op)</code>.
     *
     * <p>Both operands have to fit in 16 bits, otherwise the answer is <code>INVALID</code>.
     * ADD and SUB are done right here. MUL and DIV each have their own method below,
     * because the brief asks for dedicated functions.</p>
     */
    static AluResult execute(int a, int b, Op op) {
        // Both operands must fit in 16 bits unsigned. Anything else is an invalid request.
        if (a < 0 || a > MAX || b < 0 || b > MAX) {
            return new AluResult(Status.INVALID);
        }
        // switch works like in C. Every case ends in return, so nothing falls through to the next one.
        switch (op) {
            case Op.ADD:
                // (long) a makes the left side 64 bits first, so the sum can't wrap around.
                // fit() then checks it against MAX.
                return fit((long) a + b);
            case Op.SUB:
                // These numbers are unsigned, so a negative answer makes no sense. Report it instead.
                if (b > a) {
                    return new AluResult(Status.UNDERFLOW);
                }
                return new AluResult(Status.OK, a - b);
            case Op.MUL:
                return multiply(a, b);       // shift-and-add, below
            case Op.DIV:
                return divide(a, b);         // restoring division, below
            default:
                // Can't happen with the four values of Op, but a switch should still say what happens otherwise.
                return new AluResult(Status.INVALID);
        }
    }

    /**
     * Shift-and-add multiplication: binary long multiplication.
     *
     * <p>Example, 13 times 11. In binary 11 is <code>1011</code>, which is 8 + 2 + 1, so 13 times 11 is
     * 13 times 8, plus 13 times 2, plus 13. Shifting the multiplicand one bit left doubles it, so it goes
     * 13, 26, 52, 104. The 1 bits of the multiplier pick which of those get added up.</p>
     *
     * <p>Each turn of the loop looks at the lowest bit of the multiplier:</p>
     * <pre>
     * bit is 1?  add the multiplicand to the product
     * then       double the multiplicand (shift left by 1)
     * then       throw that bit away     (shift the multiplier right by 1)
     * </pre>
     * <p>It stops when the multiplier has no 1 bits left. For 13 times 11:</p>
     * <pre>
     * step   multiplier   low bit   product   multiplicand
     * start  1011                   0         13
     * 1      1011         1         13        26
     * 2      101          1         39        52
     * 3      10           0         39        104
     * 4      1            1         143       208
     * </pre>
     * <p>Zero needs no special case: if b is 0 the loop never runs, and if a is 0 every addition adds 0.
     * A product above 65535 comes back as <code>OVERFLOW</code>.</p>
     */
    static AluResult multiply(int a, int b) {
        long product = 0;               // 64 bits, because two 16-bit numbers can multiply to a 32-bit result
        long multiplicand = a;          // the number I add, doubled after every step
        int multiplier = b;             // the bits of b, used up from the right
        while (multiplier != 0) {
            // multiplier & 1 keeps only the lowest bit. The brackets matter: in C and in Groovy == binds
            // tighter than &, so multiplier & 1 == 1 would mean multiplier & (1 == 1).
            if ((multiplier & 1) == 1) {
                product = product + multiplicand;
            }
            multiplicand = multiplicand << 1;       // times 2
            multiplier = multiplier >> 1;           // halve, rounding down: this drops the lowest bit
        }
        return fit(product);            // OVERFLOW when the product is above 65535
    }

    /**
     * Restoring division: long division in binary, one bit of the dividend at a time.
     *
     * <p><code>remainder</code> holds what's left over so far. For each bit of a, from bit 15 down to bit 0:</p>
     * <pre>
     * 1. shift the remainder left by one and drop the next bit of a into the lowest place
     * 2. subtract b (a "trial" subtraction)
     * 3. negative? b didn't fit, so add it back (that's the "restore") and the quotient bit stays 0
     * 4. otherwise keep it and set this bit of the quotient to 1
     * </pre>
     * <p>After bit 0, the quotient is a divided by b (rounded down) and the remainder is what's left.
     * For 1250 divided by 150 that's 8 with 50 left over, the reference case from the brief.
     * WALKTHROUGH.md has the full table.</p>
     *
     * <p>16 turns, because a has 16 bits and each turn makes one bit of the quotient.
     * The remainder needs 17 bits: before the shift it's below b (at most 65535), after the shift below
     * 2 times 65536. An int holds that, plus the minus sign of the trial subtraction.</p>
     *
     * <p>Dividing by zero comes back as <code>DIV_BY_ZERO</code>. Without that check the loop would still
     * run and give a wrong answer.</p>
     */
    static AluResult divide(int a, int b) {
        if (b == 0) {
            return new AluResult(Status.DIV_BY_ZERO);
        }
        int quotient = 0;
        int remainder = 0;
        for (int bit = 15; bit >= 0; bit--) {
            // (a >> bit) & 1 reads bit number "bit" of a, and | puts it in the lowest place of the shifted remainder.
            remainder = (remainder << 1) | ((a >> bit) & 1);
            remainder = remainder - b;                  // trial subtraction, may go negative
            if (remainder < 0) {
                remainder = remainder + b;              // it didn't fit, so undo it (restore)
            } else {
                quotient = quotient | (1 << bit);       // it fitted: set bit number "bit" of the quotient
            }
        }
        return new AluResult(Status.OK, quotient, remainder);
    }

    /**
     * Brings a wide (64-bit) result back to 16 bits, or says <code>OVERFLOW</code> if it doesn't fit.
     * It's private, so only this file can call it, like a static function in C.
     */
    private static AluResult fit(long wide) {
        if (wide > MAX) {
            return new AluResult(Status.OVERFLOW);
        }
        return new AluResult(Status.OK, (int) wide);     // (int) is a cast, like in C
    }
}
