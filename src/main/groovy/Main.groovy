import groovy.transform.CompileStatic

/**
 * Where the program starts. With no command it opens the menu. With a command it runs that one command
 * and exits.
 * <pre>
 * printing-terminal                         the menu
 * printing-terminal balance card1           one command
 * printing-terminal --file other.txt list   one command on another file
 * </pre>
 *
 * <p>If you know C: <code>main(String[] args)</code> is <code>main(int argc, char argv[])</code>, except
 * args already knows its own length. Exit codes work like in C: 0 is fine, 1 is an error.</p>
 */
@CompileStatic
class Main {
    /** What the help command prints. String.join glues the lines together with a newline between each. */
    static final String HELP = String.join("\n",
        "Prepaid printing terminal",
        "",
        "Usage: printing-terminal [--file cards.txt] [command]",
        "",
        "With no command the interactive menu starts. Commands:",
        "  list                                    show the cards",
        "  balance  <card>                         show a balance",
        "  topup    <card> <amount>                add credit, for example 2.50",
        "  estimate <bw|color> <pages>             cost of a print job",
        "  maxpages <card> <bw|color>              pages the balance can pay for",
        "  pay      <card> <bw|color> <pages> --yes   pay for a print job",
        "  add      <12-digit-id>                  add a new card",
        "  help                                    show this text",
        "",
        "<card> is a 12-digit ID or an alias: card1, card2, ... (the order in the file).",
        "Commands that change data save cards.txt straight away."
    );

    /**
     * The entry point. Anything the user can get wrong (a bad command, a missing file) is a UserError.
     * It's caught here, printed to standard error, and the program ends with exit code 1.
     * Any other exception would be a bug, so it isn't caught: Java prints a stack trace with file and
     * line numbers instead.
     */
    static void main(String[] args) {
        try {
            run(args);
        } catch (UserError e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    /** The real work. I kept it apart from main so the tests can call it without ending the whole test run. */
    static void run(String[] args) {
        // Arrays.asList gives a list that can't change size, so I copy it into an ArrayList,
        // which can. The remove calls below need that.
        List<String> words = new ArrayList<String>(Arrays.asList(args));
        String path = "cards.txt";
        // --file path can come first: use that file, and take those two words out of the list.
        // && stops early, like in C, so words.get(0) is only read when the list isn't empty.
        if (words.size() > 0 && words.get(0) == "--file") {
            if (words.size() < 2) {
                throw new UserError("--file needs a path");
            }
            path = words.get(1);
            words = new ArrayList<String>(words.subList(2, words.size()));
        }
        // remove deletes the first --yes and returns true if there was one. So confirmed says whether
        // the user gave the flag, and the flag is gone before I read the command.
        boolean confirmed = words.remove("--yes");
        // help doesn't need the cards file, so it's handled before loading it.
        if (words.size() > 0 && (words.get(0) == "help" || words.get(0) == "--help" || words.get(0) == "-h")) {
            System.out.println(HELP);
            return;
        }

        Cards.Loaded loaded = Cards.load(path);              // throws a UserError if the file can't be read
        if (words.isEmpty()) {
            // no command: the interactive menu
            new Tui(path, loaded.cards).run(loaded.problems);
            return;
        }
        // one command: warn about skipped lines, run it, print the result, and save if it changed anything
        for (String problem : loaded.problems) {
            System.err.println("Warning: " + problem);
        }
        String result = Commands.execute(loaded.cards, words, confirmed);
        // I only get here if execute didn't throw, so a failed command never saves. The file is saved
        // before the result is printed, so a success message only appears once the change is really stored.
        if (Commands.changesData(words.get(0))) {
            Cards.save(path, loaded.cards);
        }
        System.out.println(result);
    }
}
