import org.junit.jupiter.api.Test

// ConvertTest: text to number and back. fromBcd reads the file format, toBcd writes it,
// and lei and parseAmount handle money text.
class ConvertTest {
    // The three sample balances of the brief (5000, 1250 and 75 bani), zero, and the largest balance.
    @Test
    void bcdToBinary() {
        assert Convert.fromBcd("0000 0000 0101 0000 0000 0000") == 5000;
        assert Convert.fromBcd("0000 0000 0001 0010 0101 0000") == 1250;
        assert Convert.fromBcd("0000 0000 0000 0000 0111 0101") == 75;
        assert Convert.fromBcd("0000 0000 0000 0000 0000 0000") == 0;
        assert Convert.fromBcd("0000 0110 0101 0101 0011 0101") == 65535;
    }

    // The same conversion the other way. The leading zeros must stay: there are always six groups.
    @Test
    void binaryToBcd() {
        assert Convert.toBcd(5000) == "0000 0000 0101 0000 0000 0000";
        assert Convert.toBcd(75) == "0000 0000 0000 0000 0111 0101";
        assert Convert.toBcd(0) == "0000 0000 0000 0000 0000 0000";
        assert Convert.toBcd(65535) == "0000 0110 0101 0101 0011 0101";
    }

    // Brief: BCD to binary to BCD recovers the same six digits, including leading zeros.
    // The first loop starts from texts, the second from numbers.
    @Test
    void roundTripKeepsAllSixDigitsIncludingLeadingZeros() {
        for (String text : ["0000 0000 0000 0000 0000 0111", "0000 0000 0000 0000 0111 0101", "0000 0000 0001 0010 0101 0000",
                            "0000 0110 0101 0101 0011 0101", "0000 0000 0000 0000 0000 0000"]) {
            assert Convert.toBcd(Convert.fromBcd(text)) == text;
        }
        for (int value : [0, 7, 75, 1250, 5000, 65535]) {
            assert Convert.fromBcd(Convert.toBcd(value)) == value;
        }
    }

    // Brief: invalid BCD digit. 1010 is 10 and 1111 is 15, and neither is a decimal digit.
    @Test
    void invalidBcdDigitIsRejected() {
        String message = TestSupport.errorOf { Convert.fromBcd("0000 0000 1010 0000 0000 0000") };
        assert message != null && message.contains("invalid BCD digit 1010");
        assert TestSupport.errorOf { Convert.fromBcd("0000 0000 0000 0000 0000 1111") } != null;
    }

    // 065536 is one above the limit and 999999 is the largest six-digit number. Both are refused.
    @Test
    void balanceAbove65535IsRejected() {
        String message = TestSupport.errorOf { Convert.fromBcd("0000 0110 0101 0101 0011 0110") };   // 065536
        assert message != null && message.contains("65535");
        assert TestSupport.errorOf { Convert.fromBcd("1001 1001 1001 1001 1001 1001") } != null;       // 999999
    }

    // Five groups, a group that is too short, a character that is not a bit, and an empty text.
    @Test
    void badShapeIsRejected() {
        assert TestSupport.errorOf { Convert.fromBcd("0000 0000 0101 0000 0000") } != null;            // five groups
        assert TestSupport.errorOf { Convert.fromBcd("0000 0000 0101 0000 0000 000") } != null;        // a short group
        assert TestSupport.errorOf { Convert.fromBcd("0000 0000 0101 0000 0000 00a0") } != null;       // not a bit
        assert TestSupport.errorOf { Convert.fromBcd("") } != null;
    }

    // Bani to lei text with two decimals. 5 bani must give 0.05, not 0.5.
    @Test
    void leiFormatting() {
        assert Convert.lei(0) == "0.00";
        assert Convert.lei(5) == "0.05";
        assert Convert.lei(75) == "0.75";
        assert Convert.lei(1250) == "12.50";
        assert Convert.lei(65535) == "655.35";
    }

    // Amounts that a top-up accepts. 12.5 means 12.50. Leading zeros are fine. Zero parses here, and the top-up refuses it later.
    @Test
    void validAmounts() {
        assert Convert.parseAmount("2.50") == 250;
        assert Convert.parseAmount("12") == 1200;
        assert Convert.parseAmount("12.5") == 1250;
        assert Convert.parseAmount("0.75") == 75;
        assert Convert.parseAmount("007") == 700;
        assert Convert.parseAmount("655.35") == 65535;
        assert Convert.parseAmount("0") == 0;            // zero parses; top-up rejects it
    }

    // Letters, nothing, a minus sign, three decimals, a dot with no decimals, a decimal comma, an exponent,
    // a space inside, and two amounts above the limit.
    @Test
    void invalidAmounts() {
        for (String text : ["abc", "", "-1", "1.234", "5.", ".5", "1,50", "1e3", "1 2", "655.36", "99999999"]) {
            assert TestSupport.errorOf { Convert.parseAmount(text) } != null : "should reject '" + text + "'";
        }
    }

    // Page counts run from 1 to 65535. Zero, one above the limit, a minus sign, a decimal, letters and nothing are refused.
    @Test
    void pageCounts() {
        assert Convert.parsePages("1") == 1;
        assert Convert.parsePages("65535") == 65535;
        assert Convert.parsePages("007") == 7;
        for (String text : ["0", "65536", "-3", "2.5", "abc", ""]) {
            assert TestSupport.errorOf { Convert.parsePages(text) } != null : "should reject '" + text + "'";
        }
    }
}
