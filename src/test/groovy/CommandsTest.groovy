import org.junit.jupiter.api.Test

// CommandsTest: the actions a user can ask for, run through Commands.execute. This is the application part of
// the brief's list of tests. Most tests also check that a refused action leaves the balance exactly as it was.
class CommandsTest {
    // Runs one command given as separate words, so the tests read like command lines.
    // confirmed is the answer to 'really pay?'.
    private static String run(List<Card> cards, boolean confirmed, String... words) {
        return Commands.execute(cards, Arrays.asList(words), confirmed);
    }

    // The reference case of the brief, step by step. 1250 bani at a tariff of 150 gives 8 pages and 50 left.
    // 3 colour pages cost 450 and leave 800. A top-up of 2.50 makes 1050, and saving and loading keeps 1050.
    @Test
    void referenceCaseFromTheBrief() {
        List<Card> cards = TestSupport.sampleCards();                    // card2 holds 1250 bani
        AluResult fit = Commands.maxPages(cards.get(1), 150);
        assert fit.value == 8 && fit.remainder == 50;
        assert run(cards, false, "maxpages", "card2", "color") == "Up to 8 color pages. Left over: 0.50 lei";

        assert run(cards, false, "estimate", "color", "3") == "3 color pages cost 4.50 lei";
        assert cards.get(1).balance == 1250;                             // an estimate does not debit

        run(cards, true, "pay", "card2", "color", "3");                  // costs 450, leaves 800
        assert cards.get(1).balance == 800;

        run(cards, false, "topup", "card2", "2.50");                     // 800 + 250
        assert cards.get(1).balance == 1050;

        String path = TestSupport.fileWith();
        Cards.save(path, cards);
        assert Cards.load(path).cards.get(1).balance == 1050;            // save and reload keep it
    }

    // Brief: exact funds. 450 bani is exactly 3 colour pages.
    @Test
    void payingWithExactFundsLeavesZero() {
        List<Card> cards = TestSupport.sampleCards();
        cards.get(2).balance = 450;
        run(cards, true, "pay", "card3", "color", "3");
        assert cards.get(2).balance == 0;
    }

    // Brief: insufficient funds. 449 bani is one bani short.
    @Test
    void insufficientFundsIsRejectedAndKeepsTheBalance() {
        List<Card> cards = TestSupport.sampleCards();
        cards.get(2).balance = 449;
        String message = TestSupport.errorOf { run(cards, true, "pay", "card3", "color", "3") };
        assert message != null && message.contains("not enough credit");
        assert cards.get(2).balance == 449;
    }

    // Brief: cancelled payment. On the command line that means no --yes. The menu version is in TuiTest.
    @Test
    void aPaymentThatIsNotConfirmedChangesNothing() {
        List<Card> cards = TestSupport.sampleCards();
        String message = TestSupport.errorOf { run(cards, false, "pay", "card1", "bw", "10") };
        assert message != null && message.contains("--yes");
        assert cards.get(0).balance == 5000;
    }

    // The tariffs: 25 bani for a black-and-white page and 150 for a colour page. Both spellings, color and colour, work.
    @Test
    void blackAndWhiteAndColourTariffs() {
        List<Card> cards = TestSupport.sampleCards();
        assert run(cards, false, "estimate", "bw", "10") == "10 bw pages cost 2.50 lei";
        assert run(cards, false, "estimate", "colour", "2") == "2 colour pages cost 3.00 lei";
        assert run(cards, false, "maxpages", "card1", "bw") == "Up to 200 bw pages. Left over: 0.00 lei";
    }

    // Brief: invalid top-up. Every bad amount must be refused and the balance must stay at 5000.
    @Test
    void invalidTopUpsAreRejectedAndKeepTheBalance() {
        List<Card> cards = TestSupport.sampleCards();
        for (String amount : ["abc", "", "-5", "1.234", "0", "0.00", "655.36"]) {
            assert TestSupport.errorOf { run(cards, false, "topup", "card1", amount) } != null : "should reject '" + amount + "'";
        }
        assert cards.get(0).balance == 5000;
    }

    // Brief: maximum balance. Exactly 65535 bani is allowed and one bani more is not.
    @Test
    void theBalanceStopsAtTheLimit() {
        List<Card> cards = TestSupport.sampleCards();
        cards.get(0).balance = 65000;
        run(cards, false, "topup", "card1", "5.35");                     // exactly 65535
        assert cards.get(0).balance == 65535;
        String message = TestSupport.errorOf { run(cards, false, "topup", "card1", "0.01") };
        assert message != null && message.contains("655.35");
        assert cards.get(0).balance == 65535;
    }

    // ALU overflow in the application: 65535 pages at 150 bani cannot be priced, and nothing is charged.
    @Test
    void aJobCostingMoreThanTheLimitIsRejected() {
        List<Card> cards = TestSupport.sampleCards();
        assert TestSupport.errorOf { run(cards, false, "estimate", "color", "65535") } != null;      // ALU overflow
        assert TestSupport.errorOf { run(cards, true, "pay", "card1", "color", "65535") } != null;
        assert cards.get(0).balance == 5000;
    }

    // Bad page counts, an unknown page type and missing arguments all give an error and not a crash.
    @Test
    void badPagesAndPageTypesAreRejected() {
        List<Card> cards = TestSupport.sampleCards();
        for (List<String> words : [["estimate", "bw", "0"], ["estimate", "bw", "65536"], ["estimate", "bw", "x"],
                                   ["estimate", "gold", "3"], ["estimate", "bw"], ["estimate"], ["maxpages", "card1", "gold"]]) {
            assert TestSupport.errorOf { Commands.execute(cards, words, false) } != null : "should reject " + words;
        }
    }

    // Brief: add a card, and reject a duplicate, through the command layer.
    @Test
    void addingCardsThroughCommands() {
        List<Card> cards = TestSupport.sampleCards();
        String message = run(cards, false, "add", "789012345672");
        assert message.contains("card4") && cards.size() == 4;
        assert TestSupport.errorOf { run(cards, false, "add", "789012345672") }.contains("already exists");
        assert cards.size() == 4;
    }

    // An unknown card or command is an error with a message.
    @Test
    void unknownCardsAndCommandsAreRejected() {
        List<Card> cards = TestSupport.sampleCards();
        assert TestSupport.errorOf { run(cards, false, "balance", "card9") } != null;
        assert TestSupport.errorOf { run(cards, false, "dance") }.contains("unknown command");
    }

    // The command line saves only after these three commands. The others never write the file.
    @Test
    void whichCommandsChangeData() {
        assert Commands.changesData("topup") && Commands.changesData("pay") && Commands.changesData("add");
        assert !Commands.changesData("list") && !Commands.changesData("balance") && !Commands.changesData("estimate");
    }
}
