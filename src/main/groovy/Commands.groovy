import groovy.transform.CompileStatic

/**
 * Everything a user can do. I wrote each command once, here, so the command line and the menu can't end up
 * disagreeing: the command line hands its arguments to execute(), and the menu asks its questions and hands
 * the answers to execute().
 *
 * <p>One rule for every method here: <b>check everything first, change the card last.</b> If anything goes
 * wrong, a UserError is thrown before the balance is touched, so a failed or cancelled operation never
 * changes anything. Main (command line) and Tui (menu) catch the UserError and show its message.</p>
 *
 * <p>The files form layers. A file only calls files to its right, never to its left:</p>
 * <pre>
 * Main, Tui, Commands, Cards, Luhn, Convert, Alu
 * </pre>
 * <p>(The menu also calls Cards and Convert directly for small things, like showing a balance.)</p>
 */
@CompileStatic
class Commands {
    /** Price of a black-and-white page, in bani. */
    static final int BW_TARIFF = 25;
    /** Price of a colour page, in bani. */
    static final int COLOR_TARIFF = 150;

    /**
     * True for the commands that change data. After these the command line saves the file,
     * and the menu marks the data as unsaved.
     */
    static boolean changesData(String command) {
        return command == "topup" || command == "pay" || command == "add";     // || is "or", like in C
    }

    /**
     * Runs one command given as a list of words, like <code>["topup", "card1", "2.50"]</code>, and returns
     * the message to show. The first word is the command and the rest are its arguments:
     * <pre>
     * list
     * balance  &lt;card&gt;
     * topup    &lt;card&gt; &lt;amount&gt;
     * estimate &lt;bw|color&gt; &lt;pages&gt;
     * maxpages &lt;card&gt; &lt;bw|color&gt;
     * pay      &lt;card&gt; &lt;bw|color&gt; &lt;pages&gt;     (only when confirmed is true)
     * add      &lt;12-digit-id&gt;
     * </pre>
     * <p><code>confirmed</code> is the answer to "really pay?". Only pay looks at it.</p>
     *
     * <p>In the messages, <code>${...}</code> puts the value of an expression into the text,
     * like the placeholders in a C printf.</p>
     */
    static String execute(List<Card> cards, List<String> words, boolean confirmed) {
        String command = words.get(0);

        if (command == "list") {
            return cardTable(cards);
        }
        if (command == "balance") {
            Card card = Cards.find(cards, arg(words, 1));          // throws a UserError when there is no such card
            return "Balance: ${Convert.lei(card.balance)} lei";
        }
        if (command == "topup") {
            Card card = Cards.find(cards, arg(words, 1));
            int amount = Convert.parseAmount(arg(words, 2));       // "2.50" becomes 250 bani, or an error
            topUp(card, amount);                                   // the only line that changes the card
            return "Topped up ${Convert.lei(amount)} lei. New balance: ${Convert.lei(card.balance)} lei";
        }
        if (command == "estimate") {
            String kind = arg(words, 1);
            int pages = Convert.parsePages(arg(words, 2));
            int cost = totalCost(tariffOf(kind), pages);           // nothing is changed: an estimate never charges
            return "${pages} ${kind} pages cost ${Convert.lei(cost)} lei";
        }
        if (command == "maxpages") {
            Card card = Cards.find(cards, arg(words, 1));
            String kind = arg(words, 2);
            AluResult fit = maxPages(card, tariffOf(kind));        // DIV: value = pages, remainder = bani left over
            return "Up to ${fit.value} ${kind} pages. Left over: ${Convert.lei(fit.remainder)} lei";
        }
        if (command == "pay") {
            // Look everything up and check it first, then the confirmation, and only then pay.
            Card card = Cards.find(cards, arg(words, 1));
            String kind = arg(words, 2);
            int pages = Convert.parsePages(arg(words, 3));
            int cost = totalCost(tariffOf(kind), pages);
            if (!confirmed) {
                throw new UserError("nothing was paid. ${pages} ${kind} pages cost ${Convert.lei(cost)} lei. Add --yes to confirm");
            }
            pay(card, cost);                                       // the only line that changes the card
            return "Paid ${Convert.lei(cost)} lei for ${pages} ${kind} pages. New balance: ${Convert.lei(card.balance)} lei";
        }
        if (command == "add") {
            Card card = Cards.add(cards, arg(words, 1));
            return "Added card ${card.id} as ${Cards.aliasOf(cards, card)} with balance 0.00 lei";
        }
        // None of the commands matched.
        throw new UserError("unknown command '${command}'. Run with help to see the commands");
    }

    /**
     * Adds credit to a card. Says no to zero, and to anything that would push the balance above 65535 bani.
     * The balance is only set on the very last line, after every check, so a rejected top-up leaves it alone.
     * This is the <code>top_up</code> function from the brief.
     */
    static void topUp(Card card, int amount) {
        if (amount == 0) {
            throw new UserError("the amount must be greater than zero");
        }
        AluResult sum = Alu.execute(card.balance, amount, Op.ADD);    // OVERFLOW when the sum is above 65535
        if (sum.status != Status.OK) {
            // How much would still fit: the limit minus the balance, worked out by the ALU's SUB.
            // It's only there to make the error message more helpful.
            int room = Alu.execute(Alu.MAX, card.balance, Op.SUB).value;
            throw new UserError("a balance cannot pass ${Convert.lei(Alu.MAX)} lei. This card can take ${Convert.lei(room)} lei more");
        }
        card.balance = sum.value;       // calls setBalance(...), which Kotlin made for var balance
    }

    /**
     * Takes the cost off the balance, or says no if the card doesn't have enough.
     * Same shape as topUp: work it out with the ALU, check the status, set the balance last.
     */
    static void pay(Card card, int cost) {
        AluResult left = Alu.execute(card.balance, cost, Op.SUB);     // UNDERFLOW when the cost is above the balance
        if (left.status != Status.OK) {
            throw new UserError("not enough credit: the job costs ${Convert.lei(cost)} lei and the card has ${Convert.lei(card.balance)} lei");
        }
        card.balance = left.value;
    }

    /** Pages times tariff, done by the ALU's MUL. Says no if the cost would be above 65535 bani. */
    static int totalCost(int tariff, int pages) {
        AluResult cost = Alu.execute(pages, tariff, Op.MUL);          // OVERFLOW above 65535 bani
        if (cost.status != Status.OK) {
            throw new UserError("that job costs more than the limit of ${Convert.lei(Alu.MAX)} lei. Try fewer pages");
        }
        return cost.value;
    }

    /**
     * Balance divided by tariff, done by the ALU's DIV. The value is how many pages the card can pay for,
     * and the remainder is the money left over. For 1250 bani at 150 a page that's 8 pages and 50 bani,
     * the reference case from the brief. The tariffs are never 0, so this can't divide by zero.
     */
    static AluResult maxPages(Card card, int tariff) {
        return Alu.execute(card.balance, tariff, Op.DIV);
    }

    /** Turns <code>bw</code> or <code>color</code> (also <code>colour</code>, any case) into the price of one page in bani. */
    static int tariffOf(String kind) {
        String name = kind.toLowerCase();
        if (name == "bw") {
            return BW_TARIFF;
        }
        // A regular expression: u? means the u is optional, so both spellings match.
        if (name.matches("colou?r")) {
            return COLOR_TARIFF;
        }
        throw new UserError("the page type must be bw or color, found '${kind}'");
    }

    /**
     * The word at this position, or an empty text if the user typed fewer words. Whoever reads it then
     * rejects the empty text with a message saying what was expected. Without this, a missing argument
     * would crash the program with an index error.
     */
    private static String arg(List<String> words, int index) {
        return index < words.size() ? words.get(index) : "";
    }

    /**
     * The cards as a table with three columns: alias (8 wide), card ID (15 wide) and balance (10 wide).
     * padRight(8) adds spaces on the right up to 8 characters, and padLeft(10) adds them on the left, which
     * lines the balances up on their right edge. The dashed line is 33 long: 8 + 15 + 10.
     */
    private static String cardTable(List<Card> cards) {
        if (cards.isEmpty()) {
            return "No cards loaded";
        }
        StringBuilder table = new StringBuilder();
        table.append("Alias".padRight(8)).append("Card ID".padRight(15)).append("Balance".padLeft(10)).append("\n");
        table.append("-".repeat(33));
        for (Card card : cards) {
            table.append("\n");
            table.append(Cards.aliasOf(cards, card).padRight(8));
            table.append(card.id.padRight(15));
            table.append((Convert.lei(card.balance) + " lei").padLeft(10));
        }
        return table.toString();
    }
}
