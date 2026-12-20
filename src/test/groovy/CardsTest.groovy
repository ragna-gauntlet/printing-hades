import org.junit.jupiter.api.Test

// CardsTest: reading and writing cards.txt, and the list of cards. Most tests write a small temporary file with
// TestSupport.fileWith, load it, and look at the cards and at the list of problems.
class CardsTest {
    // Brief: valid records. Comments and blank lines are ignored.
    @Test
    void validRecordsAreLoaded() {
        String path = TestSupport.fileWith(
            "# CARD_ID;BALANCE_BCD",
            "",
            "123456789015;0000 0000 0101 0000 0000 0000",
            "234567890129;0000 0000 0001 0010 0101 0000",
            "345678901231;0000 0000 0000 0000 0111 0101");
        Cards.Loaded loaded = Cards.load(path);
        assert loaded.problems.isEmpty();
        assert loaded.cards.size() == 3;
        assert loaded.cards.get(0).id == "123456789015" && loaded.cards.get(0).balance == 5000;
        assert loaded.cards.get(1).balance == 1250;
        assert loaded.cards.get(2).balance == 75;
    }

    // IDs are kept as text, so leading zeros are not lost. 000000000000 passes the Luhn check.
    @Test
    void leadingZerosInTheIdAreKept() {
        // 000000000000 passes Luhn, and the ID is kept as text so the zeros stay
        Cards.Loaded loaded = Cards.load(TestSupport.fileWith("000000000000;0000 0000 0000 0000 0000 0001"));
        assert loaded.cards.get(0).id == "000000000000";
    }

    // Brief: invalid BCD digit. The line is skipped and reported with its line number: line 3 here, counting the comment.
    @Test
    void invalidBcdDigitIsSkippedWithItsLineNumber() {
        String path = TestSupport.fileWith(
            "# comment",
            "123456789015;0000 0000 0101 0000 0000 0000",
            "234567890129;0000 0000 1010 0000 0000 0000");
        Cards.Loaded loaded = Cards.load(path);
        assert loaded.cards.size() == 1;
        assert loaded.problems.size() == 1;
        assert loaded.problems.get(0).startsWith("Line 3:");
        assert loaded.problems.get(0).contains("BCD");
    }

    // Brief: failed Luhn check.
    @Test
    void failedLuhnCheckIsSkipped() {
        Cards.Loaded loaded = Cards.load(TestSupport.fileWith("123456789016;0000 0000 0101 0000 0000 0000"));
        assert loaded.cards.isEmpty();
        assert loaded.problems.get(0).startsWith("Line 1:") && loaded.problems.get(0).contains("Luhn");
    }

    // Brief: duplicate identifier. The first record stays and the second is reported.
    @Test
    void duplicateIdKeepsTheFirstValidRecord() {
        String path = TestSupport.fileWith(
            "123456789015;0000 0000 0101 0000 0000 0000",
            "123456789015;0000 0000 0001 0010 0101 0000");
        Cards.Loaded loaded = Cards.load(path);
        assert loaded.cards.size() == 1;
        assert loaded.cards.get(0).balance == 5000;
        assert loaded.problems.get(0).startsWith("Line 2:");
    }

    // It is the first VALID record that counts. When the first record with an ID is invalid,
    // a later valid record with the same ID is still loaded.
    @Test
    void anInvalidFirstRecordDoesNotBlockALaterValidOneWithTheSameId() {
        String path = TestSupport.fileWith(
            "123456789015;0000 0000 1010 0000 0000 0000",
            "123456789015;0000 0000 0101 0000 0000 0000");
        Cards.Loaded loaded = Cards.load(path);
        assert loaded.cards.size() == 1 && loaded.cards.get(0).balance == 5000;
        assert loaded.problems.size() == 1;
    }

    // Three kinds of bad line (no separator, a short ID, an extra field) are reported, and the good line still loads.
    @Test
    void otherBadLinesAreReportedAndTheRestLoads() {
        String path = TestSupport.fileWith(
            "not a record",
            "12345;0000 0000 0101 0000 0000 0000",
            "234567890129;0000 0000 0001 0010 0101 0000;extra",
            "345678901231;0000 0000 0000 0000 0111 0101");
        Cards.Loaded loaded = Cards.load(path);
        assert loaded.cards.size() == 1;
        assert loaded.problems.size() == 3;
    }

    // Brief: missing file. load throws a UserError and does not return an empty list.
    @Test
    void missingFileStopsLoading() {
        String message = TestSupport.errorOf { Cards.load("no-such-folder" + File.separator + "cards.txt") };
        assert message != null && message.startsWith("cannot read");
    }

    // Brief: save and reload. A changed balance is written as BCD and read back unchanged.
    @Test
    void saveThenLoadGivesTheSameCards() {
        List<Card> cards = TestSupport.sampleCards();
        cards.get(1).balance = 1050;
        String path = TestSupport.fileWith();
        Cards.save(path, cards);
        assert new File(path).text.contains("234567890129;0000 0000 0001 0000 0101 0000");
        Cards.Loaded loaded = Cards.load(path);
        assert loaded.problems.isEmpty();
        assert loaded.cards.size() == 3;
        assert loaded.cards.get(1).balance == 1050;
        assert loaded.cards.get(2).id == "345678901231" && loaded.cards.get(2).balance == 75;
    }

    // A failed save is reported as an error. It does not crash the program.
    @Test
    void savingToAFolderThatDoesNotExistFails() {
        String message = TestSupport.errorOf { Cards.save("no-such-folder" + File.separator + "cards.txt", TestSupport.sampleCards()) };
        assert message != null && message.startsWith("cannot save");
    }

    // Brief: add a card. It starts with balance 0 and gets the next alias.
    @Test
    void addingACard() {
        List<Card> cards = TestSupport.sampleCards();
        Card added = Cards.add(cards, "789012345672");
        assert cards.size() == 4 && added.balance == 0;
        assert Cards.aliasOf(cards, added) == "card4";
    }

    // Brief: reject a duplicate. A refused ID leaves the list as it was.
    @Test
    void addingBadOrDuplicateCardsIsRejectedAndChangesNothing() {
        List<Card> cards = TestSupport.sampleCards();
        assert TestSupport.errorOf { Cards.add(cards, "123456789015") }.contains("already exists");
        assert TestSupport.errorOf { Cards.add(cards, "123456789016") }.contains("Luhn");
        assert TestSupport.errorOf { Cards.add(cards, "12345") } != null;
        assert cards.size() == 3;
    }

    // Both the alias (card2) and the 12-digit ID find the card. An unknown or empty key is an error.
    @Test
    void cardsAreFoundByIdOrAlias() {
        List<Card> cards = TestSupport.sampleCards();
        assert Cards.find(cards, "card2") == cards.get(1);
        assert Cards.find(cards, "234567890129") == cards.get(1);
        assert TestSupport.errorOf { Cards.find(cards, "card9") } != null;
        assert TestSupport.errorOf { Cards.find(cards, "") } != null;
    }

    // A line with an extra semicolon at the end is not a valid record.
    @Test
    void anExtraSemicolonAtTheEndIsRejected() {
        String path = TestSupport.fileWith("123456789015;0000 0000 0101 0000 0000 0000;");
        Cards.Loaded loaded = Cards.load(path);
        assert loaded.cards.isEmpty();
        assert loaded.problems.get(0).contains("expected CARD_ID;BALANCE_BCD");
    }

    // Some editors start a file with an invisible byte order mark. The first card must still load.
    @Test
    void aByteOrderMarkDoesNotHideTheFirstCard() {
        String path = TestSupport.fileWith("\uFEFF123456789015;0000 0000 0101 0000 0000 0000");
        Cards.Loaded loaded = Cards.load(path);
        assert loaded.problems.isEmpty();
        assert loaded.cards.get(0).id == "123456789015";
    }

    // Saving goes through a temporary file. Afterwards the file holds the new data and no temporary file is left.
    @Test
    void savingReplacesTheFileAndLeavesNoTemporaryFile() {
        String path = TestSupport.fileWith("123456789015;0000 0000 0000 0000 0000 0000");
        List<Card> cards = TestSupport.sampleCards();
        Cards.save(path, cards);
        assert Cards.load(path).cards.size() == 3;
        assert !new File(path + ".tmp").exists();
    }
}
