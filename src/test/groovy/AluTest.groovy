import org.junit.jupiter.api.Test

// AluTest: the ALU on its own. Each test calls Alu.execute and checks the status and the numbers.
// assert is Groovy's own assert. When it fails it prints the value of every part of the expression,
// which usually shows the cause at once. The comment on each test says which item of the brief it covers.
class AluTest {
    // Brief: ALU, zero operands. A zero in any place must give a normal result. A dividend of 0 gives quotient 0 and remainder 0.
    @Test
    void zeroOperands() {
        assert Alu.execute(0, 0, Op.ADD).value == 0;
        assert Alu.execute(0, 0, Op.SUB).value == 0;
        assert Alu.execute(0, 500, Op.MUL).value == 0;
        assert Alu.execute(500, 0, Op.MUL).value == 0;
        AluResult zeroDividend = Alu.execute(0, 7, Op.DIV);
        assert zeroDividend.status == Status.OK;
        assert zeroDividend.value == 0 && zeroDividend.remainder == 0;
    }

    // Brief: multiplication by one. The loop adds the multiplicand exactly once.
    @Test
    void multiplicationByOne() {
        assert Alu.execute(1234, 1, Op.MUL).value == 1234;
        assert Alu.execute(1, 1234, Op.MUL).value == 1234;
        assert Alu.execute(65535, 1, Op.MUL).value == 65535;
    }

    // 13 times 11 is the trace in WALKTHROUGH.md. 3 times 150 is three colour pages.
    // 255 times 257 is the largest product that still fits in 16 bits.
    @Test
    void multiplicationGivesTheRightProduct() {
        assert Alu.execute(13, 11, Op.MUL).value == 143;
        assert Alu.execute(3, 150, Op.MUL).value == 450;
        assert Alu.execute(255, 257, Op.MUL).value == 65535;     // the largest product that fits
    }

    // Brief: nonzero remainder. 1250 divided by 150 is the reference case of the brief: 8 pages and 50 bani left.
    @Test
    void divisionWithNonZeroRemainder() {
        AluResult result = Alu.execute(1250, 150, Op.DIV);       // the reference case from the brief
        assert result.status == Status.OK;
        assert result.value == 8;
        assert result.remainder == 50;

        AluResult small = Alu.execute(7, 2, Op.DIV);
        assert small.value == 3 && small.remainder == 1;
    }

    // The edges of the 16-bit range: the largest dividend by 1 and by itself, and a small dividend by the largest divisor.
    @Test
    void divisionExtremes() {
        assert Alu.execute(65535, 1, Op.DIV).value == 65535;
        assert Alu.execute(65535, 65535, Op.DIV).value == 1;
        AluResult tiny = Alu.execute(1, 65535, Op.DIV);
        assert tiny.value == 0 && tiny.remainder == 1;
        assert Alu.execute(100, 10, Op.DIV).remainder == 0;
    }

    // Brief: division by zero. It has its own status, and the division loop is never started.
    @Test
    void divisionByZero() {
        assert Alu.execute(5, 0, Op.DIV).status == Status.DIV_BY_ZERO;
        assert Alu.execute(0, 0, Op.DIV).status == Status.DIV_BY_ZERO;
    }

    // Brief: ADD overflow. 65535 still fits and 65536 does not.
    @Test
    void additionOverflow() {
        assert Alu.execute(65535, 0, Op.ADD).value == 65535;
        assert Alu.execute(65534, 1, Op.ADD).value == 65535;
        assert Alu.execute(65535, 1, Op.ADD).status == Status.OVERFLOW;
        assert Alu.execute(65535, 65535, Op.ADD).status == Status.OVERFLOW;
    }

    // Brief: MUL overflow. 256 times 256 is 65536, one more than fits.
    // 65535 times 65535 needs 32 bits, which is why the product is held in a long.
    @Test
    void multiplicationOverflow() {
        assert Alu.execute(256, 256, Op.MUL).status == Status.OVERFLOW;        // 65536
        assert Alu.execute(65535, 65535, Op.MUL).status == Status.OVERFLOW;    // needs 32 bits
        assert Alu.execute(65535, 2, Op.MUL).status == Status.OVERFLOW;
    }

    // Brief: SUB underflow. Equal numbers give 0, and a negative result is UNDERFLOW.
    @Test
    void subtractionUnderflow() {
        assert Alu.execute(5, 5, Op.SUB).value == 0;
        assert Alu.execute(5, 6, Op.SUB).status == Status.UNDERFLOW;
        assert Alu.execute(0, 1, Op.SUB).status == Status.UNDERFLOW;
    }

    // The width is enforced: an operand outside 0 to 65535 is refused with INVALID.
    @Test
    void operandsOutsideSixteenBitsAreInvalid() {
        assert Alu.execute(65536, 1, Op.ADD).status == Status.INVALID;
        assert Alu.execute(1, 65536, Op.MUL).status == Status.INVALID;
        assert Alu.execute(-1, 1, Op.ADD).status == Status.INVALID;
    }
}
