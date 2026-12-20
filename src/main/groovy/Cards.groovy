import groovy.transform.CompileStatic
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.regex.Pattern

/**
 * The list of cards: reading cards.txt, writing it back, and finding and adding cards.
 * In memory a card is a Card object (see Types.kt), which is an ID and a balance.
 *
 * <p>The file has one card per line: a 12-digit ID, a semicolon, and the balance as six BCD groups.
 * Blank lines and lines starting with # are skipped.</p>
 * <pre>
 * 123456789015;0000 0000 0101 0000 0000 0000
 * </pre>
 *
 * <p>Problems come in two sizes:</p>
 * <ul>
 * <li>A bad line isn't fatal. load() writes it down with its line number and the reason, and carries on.</li>
 * <li>A file that can't be read at all is fatal. load() throws, and Main prints the message and stops.</li>
 * </ul>
 */
@CompileStatic
class Cards {
    /** A card ID is always 12 digits. */
    static final int ID_LENGTH = 12;

    // A card ID as a regular expression: [0-9] is one digit, and {12} means exactly twelve of them.
    private static final Pattern CARD_ID = Pattern.compile("[0-9]{" + ID_LENGTH + "}");

    /**
     * What load() hands back: the cards that made it in, and one message for every line that didn't.
     * It's a small holder with two lists, like a C struct with two fields. A <code>List&lt;Card&gt;</code>
     * is an array that can grow and only holds Card objects. final means a field is set once, in the constructor.
     */
    static class Loaded {
        final List<Card> cards;
        final List<String> problems;

        /** A constructor sets up a new object. <code>this</code> is the object being built. */
        Loaded(List<Card> cards, List<String> problems) {
            this.cards = cards;
            this.problems = problems;
        }
    }

    /**
     * Throws a UserError unless the ID is exactly 12 digits and passes the Luhn check.
     * Used when loading the file and when adding a card. The shape is checked first and Luhn last,
     * so the message always names the first thing that's wrong.
     */
    static void checkId(String id) {
        // matches() needs the whole text to fit, so 11 or 13 digits, or a letter, all get refused.
        if (!CARD_ID.matcher(id).matches()) {
            throw new UserError("card ID must be exactly " + ID_LENGTH + " digits");
        }
        if (!Luhn.isValid(id)) {
            throw new UserError("card ID " + id + " fails the Luhn check");
        }
    }

    /**
     * Reads the file and returns the good cards, plus one message for every line it skipped.
     * A bad line never stops the loading. It's reported with its line number and the reason, and skipped.
     * If the same ID shows up twice, the first good one wins. Only a file that can't be read at all stops
     * the program.
     */
    static Loaded load(String path) {
        List<String> lines;
        try {
            // new File(path) names the file, and readLines() reads it all into a list, one String per line.
            // A missing or unreadable file throws an IOException, caught below.
            lines = new File(path).readLines();
        } catch (IOException e) {
            // e.getMessage() already has the path and the reason, like
            // "missing.txt (No such file or directory)". I pass it on as a UserError.
            throw new UserError("cannot read " + e.getMessage());
        }
        List<Card> cards = new ArrayList<Card>();            // an empty growable array
        List<String> problems = new ArrayList<String>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            // Some editors put an invisible byte order mark (BOM, the character FEFF) at the very start of a
            // file. trim doesn't remove it, so without this the first card's ID would fail the check.
            if (i == 0 && line.startsWith("﻿")) {
                line = line.substring(1);
            }
            line = line.trim();                              // trim removes spaces at both ends, and a stray carriage return
            // Skip blank lines and comment lines. continue jumps to the next turn of the loop, like in C.
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            try {
                Card card = parseRecord(line);               // throws a UserError when the line is bad
                // If an ID shows up twice, only the first good record is kept.
                // The second one is reported like any other bad line.
                if (exists(cards, card.id)) {
                    throw new UserError("card " + card.id + " appears twice, the first valid record is kept");
                }
                cards.add(card);
            } catch (UserError e) {
                // i counts from 0, but people count lines from 1, hence i + 1
                problems.add("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        return new Loaded(cards, problems);
    }

    /** Turns one line of the file into a Card. Any problem throws a UserError saying what's wrong with the line. */
    private static Card parseRecord(String line) {
        // Cut the line at the semicolon: the ID and the balance. The -1 keeps empty parts at the end,
        // so a line with an extra semicolon at the end has three parts and is rejected.
        String[] parts = line.split(";", -1);
        if (parts.length != 2) {
            throw new UserError("expected CARD_ID;BALANCE_BCD");
        }
        String id = parts[0].trim();
        checkId(id);
        return new Card(id, Convert.fromBcd(parts[1]));      // new creates the object. fromBcd throws if the balance is bad.
    }

    /**
     * Writes every card and its current balance back to the file, in the same BCD format.
     * The whole file is rewritten, so comments and rejected lines from the old file are gone.
     *
     * <p>The text goes into a temporary file next to cards.txt first, and only when that has been written
     * completely does it replace cards.txt, in one step. If the program is stopped or the disk fails halfway,
     * the old cards.txt is still there, untouched, instead of a half-written or empty file.</p>
     */
    static void save(String path, List<Card> cards) {
        StringBuilder text = new StringBuilder("# CARD_ID;BALANCE_BCD\n");    // a StringBuilder is a string that can grow
        for (Card card : cards) {
            text.append(card.id).append(";").append(Convert.toBcd(card.balance)).append("\n");
        }
        File target = new File(path).getAbsoluteFile();
        File temp = new File(target.getParentFile(), target.getName() + ".tmp");
        try {
            temp.write(text.toString(), "UTF-8");
            // ATOMIC_MOVE swaps the files in a single step, so nothing can ever see a half-finished cards.txt
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            temp.delete();                                   // don't leave a half-written temporary file behind
            throw new UserError("cannot save " + e.getMessage());
        }
    }

    /**
     * A card's alias is its position in the list: card1, card2 and so on.
     * indexOf counts from 0 and aliases start at 1, hence the + 1.
     */
    static String aliasOf(List<Card> cards, Card card) {
        return "card" + (cards.indexOf(card) + 1);
    }

    /**
     * Finds a card by its 12-digit ID or by its alias, or throws a UserError if there's no match.
     * == between two Strings compares the text, so it does what <code>strcmp(a, b) == 0</code> does in C.
     */
    static Card find(List<Card> cards, String key) {
        for (Card card : cards) {
            if (card.id == key || aliasOf(cards, card) == key) {
                return card;
            }
        }
        throw new UserError("no card matches '" + key + "'. Use a 12-digit ID or an alias like card1");
    }

    /**
     * Adds a new card with a zero balance, after checking the format, the Luhn digit, and that the ID is new.
     * The card only goes in after every check has passed, so a refused ID never changes the list.
     */
    static Card add(List<Card> cards, String id) {
        checkId(id);
        if (exists(cards, id)) {
            throw new UserError("card " + id + " already exists");
        }
        Card card = new Card(id, 0);
        cards.add(card);
        return card;
    }

    /** True when a card with this ID is already in the list. */
    private static boolean exists(List<Card> cards, String id) {
        for (Card card : cards) {
            if (card.id == id) {
                return true;
            }
        }
        return false;
    }
}
