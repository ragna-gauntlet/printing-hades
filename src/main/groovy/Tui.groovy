import groovy.transform.CompileStatic

/**
 * The interactive menu (a text user interface, or TUI).
 *
 * <p>It paints the whole screen near-black, writes in off-white, and uses three accent colours as filled
 * labels: plum for notes, teal for "done" and brick for errors. Every label also has a word on it
 * (Note, OK, Error), so nothing depends on colour alone. The colours are 24-bit, so the terminal has to
 * support them (Windows Terminal, iTerm2, most Linux terminals).</p>
 *
 * <p><b>How the screen works.</b> The program prints text, and the terminal also obeys special
 * sequences that start with the ESC character (code 27). In C you'd write <code>printf("\033[...")</code>.
 * Here the same character is written as the Unicode escape 1B, which is 27 in hexadecimal. The ones I use:</p>
 * <pre>
 * ESC[38;2;R;G;Bm   text colour R,G,B (each 0 to 255)
 * ESC[48;2;R;G;Bm   background colour
 * ESC[0m            reset colours and bold
 * ESC[1m            bold
 * ESC[2J            clear the screen
 * ESC[H             cursor to the top left
 * ESC[?1049h        switch to the alternate screen
 * ESC[?1049l        switch back
 * </pre>
 * <p>Editors like vim use the alternate screen: when the program ends, the terminal shows
 * what was there before, instead of leaving the menu behind.</p>
 *
 * <p><b>How the code is shaped.</b> mainMenu and cardMenu are loops. Each turn they draw the screen, read
 * one line with ask(), act on it, and keep the result in <code>notice</code> for the next draw() to show.
 * A UserError from any command is caught in the loop and becomes a red Error message. The commands
 * themselves are in Commands, which the command line uses too.</p>
 */
@CompileStatic
class Tui {
    /**
     * The palette, as 0xRRGGBB: hexadecimal, two digits each for red, green and blue.
     * The README explains where the five colours come from (Adobe Color, with a colour-blind check).
     */
    static final int NEAR_BLACK = 0x0D0D0D;
    static final int OFF_WHITE = 0xF0F2F2;
    static final int PLUM = 0x6B3945;
    static final int TEAL = 0x3A6173;
    static final int BRICK = 0xB34D4B;

    static final int WIDTH = 56;                     // width of the title band, in characters
    static final String ESC = "\u001B[";             // the escape character followed by [, the start of every sequence
    static final String BASE = ESC + "0m" + bg(NEAR_BLACK) + fg(OFF_WHITE);    // reset, then the normal colours
    static final String BOLD = ESC + "1m";

    /**
     * The main menu. <code>['1': 'text', ...]</code> is a map written out directly, and it keeps the order
     * I wrote it in. The key is what the user types, the value is the text shown next to it.
     */
    static final Map<String, String> MAIN_MENU = [
        '1': 'List available cards',
        '2': 'Select a card',
        '3': 'Add a new card',
        '4': 'Save changes',
        '0': 'Exit',
    ];

    static final Map<String, String> CARD_MENU = [
        '1': 'Display balance',
        '2': 'Top up balance',
        '3': 'Estimate printing cost',
        '4': 'Show maximum affordable pages',
        '5': 'Pay for printing',
        '0': 'Return to main menu',
    ];

    /**
     * The cards file, used when saving. These fields are like a struct that all the methods below share.
     * Inside a method they're used by name (the object itself is <code>this</code>).
     */
    private final String path;                      // the cards file, used when saving
    private final List<Card> cards;                 // all the cards, shared with the command layer
    private boolean unsaved = false;                // true after a change that has not been saved to the file yet
    /**
     * True while the alternate screen is showing. static means one value for the whole program, not one per
     * menu. volatile is there because the shutdown hook runs on another thread, and volatile makes sure it
     * sees the latest value.
     */
    private static volatile boolean screenActive = false;     // true while the alternate screen is shown
    private final BufferedReader input = new BufferedReader(new InputStreamReader(System.in));    // reads lines from the keyboard

    Tui(String path, List<Card> cards) {
        this.path = path;
        this.cards = cards;
    }

    /** Shows the menu until the user exits. problems are the records that were skipped when loading. */
    void run(List<String> problems) {
        System.out.print(ESC + "?1049h");                                  // use the alternate screen
        screenActive = true;
        // A shutdown hook is a thread that Java runs when the program is ending, including when it is
        // stopped with Ctrl-C. { leaveScreen() } as Runnable is a small unnamed function (a closure) that
        // calls leaveScreen when that thread runs. It puts the terminal back even when the program is killed.
        Runtime.getRuntime().addShutdownHook(new Thread({ leaveScreen() } as Runnable));   // also on Ctrl-C
        try {
            mainMenu(problems);
        } finally {
            // finally runs whether mainMenu returned normally or threw an exception, so a crash also gives the
            // terminal back before Java prints the stack trace. Otherwise the trace would be lost on the alternate screen.
            leaveScreen();                                                 // before any stack trace is printed
        }
    }

    /** Goes back to the normal screen and colours. Does nothing when that has already happened. */
    static void leaveScreen() {
        if (screenActive) {
            System.out.print(ESC + "0m" + ESC + "?1049l");
            System.out.flush();                      // make sure the text is sent now and not kept in a buffer
            screenActive = false;
        }
    }

    // ---------------------------------------------------------------- menus

    /** The main menu loop. It ends when leave() says it's fine to exit. */
    private void mainMenu(List<String> problems) {
        // notice is the message that the next screen shows under the status lines, already formatted with a label.
        String notice = "";
        if (problems.size() > 0) {
            // records that were skipped while loading cards.txt are shown on the first screen
            notice = note("Skipped " + problems.size() + " invalid record(s):\n" + String.join("\n", problems));
        }
        while (true) {
            // LinkedHashMap is a map that keeps the order in which entries were added. The rows are shown in this order.
            Map<String, String> details = new LinkedHashMap<String, String>();
            details.put("Cards", cards.size() + " loaded");
            details.put("Unsaved", unsaved ? "yes" : "no");
            draw("Main menu", details, notice, MAIN_MENU);
            notice = "";                                  // the message is shown once, then cleared
            try {
                String choice = ask("Choose");
                if (choice == "1") {
                    notice = indent(command("list"));     // the card table, shown as the notice of the next screen
                } else if (choice == "2") {
                    System.out.println(indent(command("list")));            // show the aliases before asking
                    cardMenu(Cards.find(cards, ask("Card alias or 12-digit ID")));
                } else if (choice == "3") {
                    notice = ok(command("add", ask("New 12-digit card ID")));
                } else if (choice == "4") {
                    save();
                    notice = ok("Saved " + cards.size() + " cards to " + path);
                } else if (choice == "0") {
                    if (leave()) {
                        return;                           // leave the loop and the method: back to run()
                    }
                } else {
                    notice = error("'" + choice + "' is not an option. Type a number from the menu");
                }
            } catch (UserError e) {
                // Any command, parse or save error ends up here, and becomes an Error label on the next screen.
                notice = error(e.getMessage());
            }
        }
    }

    /** The menu for one card. Same shape as mainMenu. return goes back to the main menu. */
    private void cardMenu(Card card) {
        String notice = "";
        while (true) {
            Map<String, String> details = new LinkedHashMap<String, String>();
            details.put("Card", card.id + "  (" + Cards.aliasOf(cards, card) + ")");
            details.put("Balance", Convert.lei(card.balance) + " lei");
            draw("Card menu", details, notice, CARD_MENU);
            notice = "";
            try {
                String choice = ask("Choose");
                if (choice == "1") {
                    notice = note(command("balance", card.id));
                } else if (choice == "2") {
                    // The arguments of a call are evaluated from left to right, so the question is asked first.
                    notice = ok(command("topup", card.id, ask("Amount in lei, like 12.50")));
                } else if (choice == "3") {
                    notice = note(command("estimate", ask("Page type (bw or color)"), ask("Number of pages")));
                } else if (choice == "4") {
                    notice = note(command("maxpages", card.id, ask("Page type (bw or color)")));
                } else if (choice == "5") {
                    notice = pay(card);
                } else if (choice == "0") {
                    return;
                } else {
                    notice = error("'" + choice + "' is not an option. Type a number from the menu");
                }
            } catch (UserError e) {
                notice = error(e.getMessage());
            }
        }
    }

    /** Shows the price, asks for confirmation, and only then pays. */
    private String pay(Card card) {
        String kind = ask("Page type (bw or color)");
        String pages = ask("Number of pages");
        // An estimate changes nothing. Running it first also checks both answers, so a bad page type or
        // page count throws here, before the user is asked to confirm anything.
        String quote = command("estimate", kind, pages);                  // also validates both answers
        String answer = ask(quote + ". Pay now? (y or n)");
        // Anything except y counts as no: the safe answer when in doubt.
        if (!answer.equalsIgnoreCase("y")) {
            return note("Payment cancelled. Nothing was charged");
        }
        // true is the confirmation that Commands.execute needs for pay
        return ok(execute(Arrays.asList("pay", card.id, kind, pages), true));
    }

    /**
     * Writes the file. unsaved is cleared only when saving worked: if Cards.save throws, the next line
     * never runs and the changes stay marked as unsaved.
     */
    private void save() {
        Cards.save(path, cards);
        unsaved = false;                  // only reached when saving worked
    }

    /** True when it's fine to leave. Unsaved changes: save, discard or cancel. */
    private boolean leave() {
        if (!unsaved) {
            return true;
        }
        String answer = ask("Unsaved changes. Save, discard or cancel? (s, d or c)");
        if (answer.equalsIgnoreCase("s")) {
            save();                       // when this fails the UserError goes up to the menu loop, and the program stays in the menu
            return true;
        }
        // d means discard: leave without saving. Anything else, such as c, means stay in the menu.
        return answer.equalsIgnoreCase("d");
    }

    /**
     * Runs a command without confirmation. String... words means "any number of Strings", like a C function
     * with a variable argument list. Inside the method, words is an array.
     */
    private String command(String... words) {
        return execute(Arrays.asList(words), false);
    }

    /**
     * Runs a command in the command layer and remembers when it changed something, so that exiting
     * can offer to save. unsaved is only set after Commands.execute returned: a failed command throws first.
     */
    private String execute(List<String> words, boolean confirmed) {
        String result = Commands.execute(cards, words, confirmed);
        if (Commands.changesData(words.get(0))) {
            unsaved = true;
        }
        return result;
    }

    // ---------------------------------------------------------------- input and output

    /** Prints the question and reads one line of input. */
    private String ask(String question) {
        System.out.print("  " + boldText(question) + " > ");
        String line = input.readLine();               // waits for Enter. Returns null when there is no more input.
        if (line == null) {
            System.exit(0);               // end of input (Ctrl-D): quit
        }
        return line.trim();
    }

    /** Draws one whole screen: the title band, the status lines, the notice (if there is one) and the menu. */
    private void draw(String subtitle, Map<String, String> details, String notice, Map<String, String> menu) {
        System.out.print(BASE + ESC + "2J" + ESC + "H");                // paint the whole screen, cursor to the top
        System.out.println();
        System.out.println(band("Prepaid printing terminal", true));
        System.out.println(band(subtitle, false));
        System.out.println();
        // details.entrySet() gives the key and value of every entry, in order
        for (Map.Entry<String, String> row : details.entrySet()) {
            System.out.println("  " + row.getKey().padRight(10) + boldText(row.getValue()));
        }
        System.out.println();
        if (notice.length() > 0) {
            System.out.println(notice);
            System.out.println();
        }
        for (Map.Entry<String, String> item : menu.entrySet()) {
            System.out.println("  " + key(item.getKey()) + "  " + item.getValue());
        }
        System.out.println();
    }

    // ---------------------------------------------------------------- colours and labels

    /**
     * The escape sequence for a text colour. rgb holds red, green and blue as three bytes, 0xRRGGBB.
     * (rgb &gt;&gt; 16) &amp; 255 moves the red byte down to the lowest place and masks off everything above it.
     * (rgb &gt;&gt; 8) &amp; 255 is green, and rgb &amp; 255 is blue. 255 is 0xFF, eight 1 bits.
     */
    static String fg(int rgb) {
        return ESC + "38;2;" + ((rgb >> 16) & 255) + ";" + ((rgb >> 8) & 255) + ";" + (rgb & 255) + "m";
    }

    /** The same for a background colour (38 becomes 48). */
    static String bg(int rgb) {
        return ESC + "48;2;" + ((rgb >> 16) & 255) + ";" + ((rgb >> 8) & 255) + ";" + (rgb & 255) + "m";
    }

    /**
     * Applies the codes to the text, then goes back to the normal colours. Without the BASE at the end,
     * a colour would carry on into everything printed after it.
     */
    private static String style(String codes, String text) {
        return codes + text + BASE;
    }

    private static String boldText(String text) {
        return style(BOLD, text);
    }

    /**
     * The title band across the top: off-white on plum. padRight fills the text with spaces up to WIDTH,
     * so the coloured background fills the whole band instead of stopping after the last letter.
     */
    private static String band(String text, boolean strong) {
        return style(bg(PLUM) + (strong ? BOLD : ""), ("  " + text).padRight(WIDTH));
    }

    /** A menu key: near-black on off-white. */
    private static String key(String text) {
        return style(bg(OFF_WHITE) + fg(NEAR_BLACK), " " + text + " ");
    }

    /**
     * A status label with a word in it: off-white on the accent colour. The word is padded to 5 characters
     * so all the labels are the same width.
     */
    private static String label(int fill, String word) {
        return style(bg(fill) + BOLD, " " + word.padRight(5) + " ");
    }

    /** Puts two spaces in front of every line of the text. */
    private static String indent(String text) {
        return "  " + text.replace("\n", "\n  ");
    }

    /**
     * A message after a label. Long lines are wrapped, and further lines are lined up under the first one.
     * 10 is the width of the margin (2) plus the label (7) plus the space after it (1).
     */
    private static String message(int fill, String word, String text) {
        return "  " + label(fill, word) + " " + wrap(text, WIDTH - 10).replace("\n", "\n" + " ".repeat(10));
    }

    /**
     * Breaks the text into lines of at most <code>width</code> characters, always at a space.
     * Words are added to the current line while they fit. A word that doesn't fit starts a new line.
     * The text is handled one paragraph (one line break) at a time, so existing line breaks are kept.
     */
    private static String wrap(String text, int width) {
        List<String> lines = new ArrayList<String>();
        for (String paragraph : text.split("\n")) {
            String line = "";
            for (String word : paragraph.split(" ")) {
                if (line.length() > 0 && line.length() + 1 + word.length() > width) {
                    lines.add(line);               // the word does not fit: finish this line
                    line = word;                   // and start the next one with the word
                } else {
                    line = line.length() == 0 ? word : line + " " + word;
                }
            }
            lines.add(line);
        }
        return String.join("\n", lines);
    }

    /** The three kinds of message. Each has a label with a word in it, and its own colour. */
    private static String ok(String text) {
        return message(TEAL, "OK", text);             // something was done
    }

    private static String note(String text) {
        return message(PLUM, "Note", text);           // information
    }

    /**
     * Error messages start with a lower-case letter so they also read well after "Error:" on the command line.
     * Here the first letter is made a capital, because the label already says Error.
     */
    private static String error(String text) {
        return message(BRICK, "Error", text.substring(0, 1).toUpperCase() + text.substring(1));
    }
}
