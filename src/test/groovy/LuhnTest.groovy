import org.junit.jupiter.api.Test

// LuhnTest: the check digit of a card ID.
class LuhnTest {
    // The brief says these three sample IDs pass the Luhn check.
    @Test
    void sampleIdsFromTheBriefAreValid() {
        assert Luhn.isValid("123456789015");
        assert Luhn.isValid("234567890129");
        assert Luhn.isValid("345678901231");
    }

    // Brief: failed Luhn check. Changing the check digit, a middle digit or the second digit makes the total stop ending in 0.
    @Test
    void changingAnyDigitBreaksTheCheck() {
        assert !Luhn.isValid("123456789016");    // wrong check digit
        assert !Luhn.isValid("123456789025");    // a middle digit changed
        assert !Luhn.isValid("133456789015");
        assert !Luhn.isValid("000000000001");
    }

    // An easy case to forget: twelve zeros add up to 0, which ends in 0, so they pass.
    @Test
    void allZerosPass() {
        assert Luhn.isValid("000000000000");     // the sum is 0, which ends in 0
    }

    // Cards.checkId tests the length and the characters before the Luhn digit, so the message names the first problem.
    @Test
    void cardIdFormatIsCheckedBeforeLuhn() {
        String tooShort = TestSupport.errorOf { Cards.checkId("12345") };
        assert tooShort != null && tooShort.contains("12 digits");
        assert TestSupport.errorOf { Cards.checkId("12345678901a") } != null;
        assert TestSupport.errorOf { Cards.checkId("1234567890123") } != null;
        String badLuhn = TestSupport.errorOf { Cards.checkId("123456789016") };
        assert badLuhn != null && badLuhn.contains("Luhn");
        assert TestSupport.errorOf { Cards.checkId("123456789015") } == null;
    }
}
