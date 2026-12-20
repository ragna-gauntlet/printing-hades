# Walkthrough

This file is for reading the code, not for running it. It follows the order in which the files depend on each other, so each one only uses things you have already seen. The traces are copied from running the real code.

## The six sentences

Almost everything the project is graded on fits in six sentences. If you can write each loop from its sentence, you know the code.

1. Multiply: go through the bits of `b` from the lowest; when a bit is 1, add `a` to the product; after every bit, double `a` and halve `b`.
2. Divide: go through the bits of `a` from the highest; bring the bit into the remainder; subtract `b`; if the result is negative add `b` back, otherwise set that bit of the quotient.
3. Binary to BCD: divide by 10 six times; each remainder is the next digit from the right; write each digit as four bits.
4. BCD to binary: read the four bits of each group as a number from 0 to 9, then `value = value * 10 + digit`.
5. Luhn: from the right, double every second digit (subtract 9 if the double is above 9), add them all up, and check that the total divided by 10 leaves 0.
6. Every action checks first and changes the balance last, so a failure never leaves a half-done change.

In sentence 4 the `*` is only for explanation. The code asks the ALU's MUL to multiply by 10.

## The files

```
Alu.groovy       the three arithmetic routines
Convert.groovy   text to numbers and back, built on the ALU
Luhn.groovy      the card number check, built on the ALU
Cards.groovy     cards.txt, aliases, adding cards
Commands.groovy  every action a user can ask for
Tui.groovy       the menu
Main.groovy      picks the menu or runs one command
Types.kt         Op, Status, AluResult, Card, UserError (Kotlin)
```

Read `Alu.groovy` first and completely. Then `Convert.groovy` and `Luhn.groovy`. The other four files are plumbing: they read a file, call those three, and print the result.

## Reading Groovy as a C programmer

- Braces, semicolons, `for (int i = 0; i < n; i++)`, `&`, `|`, `<<` and `>>` mean what they mean in C.
- `@CompileStatic` above a class makes the compiler check types the way Java does. An `int` is a real 32-bit `int`, and a `long` is 64 bits.
- `==` between two strings compares the text, like `strcmp(a, b) == 0` in C. It does not compare addresses.
- A literal in single or double quotes is a string, never a `char`. `'0'` is not 48. That is why `Convert.codeAt(text, i)` exists: it returns the character code at position `i`, like `text[i]` in C, and `Convert.ZERO` is 48.
- `"cost ${Convert.lei(cost)} lei"` puts the value of the expression into the string.
- `card.balance` calls `getBalance()` and `card.balance = 5` calls `setBalance(5)`. Kotlin generates those methods for `val` and `var` fields.
- `&` ranks below `==`, as in C, so write `(x & 1) == 1`.
- `static` methods are the equivalent of C functions: `Alu.execute(...)`. Methods are public unless marked `private`.

## The ALU

`Alu.execute(a, b, op)` first checks that both operands are between 0 and 65535. Then a `switch` picks the operation. ADD and SUB use the normal `+` and `-`, with a `long` for the sum so an overflow is seen. MUL and DIV call `multiply` and `divide`.

### multiply

```groovy
long product = 0;
long multiplicand = a;
int multiplier = b;
while (multiplier != 0) {
    if ((multiplier & 1) == 1) {
        product = product + multiplicand;
    }
    multiplicand = multiplicand << 1;
    multiplier = multiplier >> 1;
}
```

13 times 11. In binary 11 is `1011`, which is 8 + 2 + 1, so 13 times 11 is 13 times 8, plus 13 times 2, plus 13. Shifting the multiplicand left doubles it, so it is worth 13, 26, 52, 104 and so on. The bits of the multiplier that are 1 choose which of those to add.

| step | multiplier before the step | low bit | product after | multiplicand after |
|---|---|---|---|---|
| start | 1011 (11) | | 0 | 13 |
| 1 | 1011 | 1 | 13 | 26 |
| 2 | 101 | 1 | 39 | 52 |
| 3 | 10 | 0 | 39 | 104 |
| 4 | 1 | 1 | 143 | 208 |

The loop stops when the multiplier is 0. The answer is 143. The product is a `long` because two 16-bit numbers can multiply to 32 bits. `fit()` then compares it with 65535 and returns `OVERFLOW` if it is larger.

Boundary cases: if `b` is 0 the loop never runs and the product is 0. If `b` is 1 the loop adds `a` once. If `a` is 0 every addition adds 0.

### divide

```groovy
int quotient = 0;
int remainder = 0;
for (int bit = 15; bit >= 0; bit--) {
    remainder = (remainder << 1) | ((a >> bit) & 1);
    remainder = remainder - b;
    if (remainder < 0) {
        remainder = remainder + b;
    } else {
        quotient = quotient | (1 << bit);
    }
}
```

This is long division in binary. Each step brings down the next bit of the dividend, then tries to subtract the divisor. If the result is negative the divisor did not fit: it is added back (this is the restore that gives the method its name) and that quotient bit stays 0. Otherwise the subtraction stays and that quotient bit is 1.

1250 divided by 150. The bits of 1250 above bit 10 are all 0, so they only push zeros into the remainder and the table starts at bit 10.

| bit | dividend bit | remainder after bringing the bit down | minus 150 | what happens | remainder | quotient so far |
|---|---|---|---|---|---|---|
| 10 | 1 | 1 | -149 | negative, restore | 1 | 0 |
| 9 | 0 | 2 | -148 | negative, restore | 2 | 0 |
| 8 | 0 | 4 | -146 | negative, restore | 4 | 0 |
| 7 | 1 | 9 | -141 | negative, restore | 9 | 0 |
| 6 | 1 | 19 | -131 | negative, restore | 19 | 0 |
| 5 | 1 | 39 | -111 | negative, restore | 39 | 0 |
| 4 | 0 | 78 | -72 | negative, restore | 78 | 0 |
| 3 | 0 | 156 | 6 | keep, quotient bit is 1 | 6 | 1000 |
| 2 | 0 | 12 | -138 | negative, restore | 12 | 1000 |
| 1 | 1 | 25 | -125 | negative, restore | 25 | 1000 |
| 0 | 0 | 50 | -100 | negative, restore | 50 | 1000 |

The quotient `1000` is 8 and the remainder is 50, which is the reference case in the brief. The remainder register stays below 2 times the divisor, so 17 bits are enough, and the sign is needed for the check `remainder < 0`.

A divisor of 0 is rejected before the loop with `DIV_BY_ZERO`. Without that check the subtraction would never be negative and the answer would be wrong.

## Conversions

A balance is a whole number of bani. In the file it is six decimal digits, each written as four bits (BCD). 1250 bani is the digits `0 0 1 2 5 0`, so `0000 0000 0001 0010 0101 0000`. The leading zeros are part of the format: the file always has six groups.

### toBcd

The ALU's DIV by 10 gives the last digit as the remainder and the rest of the number as the value. Doing that six times peels off the digits from the right.

| number | divided by 10 | last digit |
|---|---|---|
| 1250 | 125 | 0 |
| 125 | 12 | 5 |
| 12 | 1 | 2 |
| 1 | 0 | 1 |
| 0 | 0 | 0 |
| 0 | 0 | 0 |

Each digit goes into the group at the right position (`groups[i]`, counting down from the last), and `fourBits` turns it into text by testing bit 3, 2, 1 and 0 with `(digit >> bit) & 1`.

### fromBcd

`nibbleValue` reads one group of four characters as a number. For `0101` it starts at 0, then `(0 << 1) | 0`, `(0 << 1) | 1`, `(1 << 1) | 0`, `(2 << 1) | 1`, which ends at 5. A value above 9 is not a decimal digit, so the record is rejected with the group in the message.

Each digit is then added to the balance with `appendDigit`, which asks the ALU for `value times 10` and then for `plus digit`. If either step overflows, the balance is above 65535 and the record is rejected.

| digit | value times 10 plus digit |
|---|---|
| 0 | 0 |
| 0 | 0 |
| 1 | 1 |
| 2 | 12 |
| 5 | 125 |
| 0 | 1250 |

The same `digitsToNumber` is used for amounts and page counts. `parseAmount("12.50")` pads the decimals to two digits, glues them to the whole part to get the digits `1250`, and converts those. That is why no multiplication by 100 is needed.

## Luhn

For `123456789015`, counting positions from the right starting at 0:

| position from right | digit | doubled? | value used | running sum |
|---|---|---|---|---|
| 0 | 5 | no | 5 | 5 |
| 1 | 1 | yes (2) | 2 | 7 |
| 2 | 0 | no | 0 | 7 |
| 3 | 9 | yes (18), minus 9 | 9 | 16 |
| 4 | 8 | no | 8 | 24 |
| 5 | 7 | yes (14), minus 9 | 5 | 29 |
| 6 | 6 | no | 6 | 35 |
| 7 | 5 | yes (10), minus 9 | 1 | 36 |
| 8 | 4 | no | 4 | 40 |
| 9 | 3 | yes (6) | 6 | 46 |
| 10 | 2 | no | 2 | 48 |
| 11 | 1 | yes (2) | 2 | 50 |

The sum is 50. The ALU's DIV of 50 by 10 leaves a remainder of 0, so the number is valid. `(i & 1) == 1` is true for the odd positions, which are the digits that get doubled. Doubling is `digit + digit` because the brief forbids `*`.

## A failure never changes a balance

Look at `Commands.pay`:

```groovy
AluResult left = Alu.execute(card.balance, cost, Op.SUB);
if (left.status != Status.OK) {
    throw new UserError("not enough credit: ...");
}
card.balance = left.value;
```

The subtraction is done on copies of the numbers. If it fails, the exception leaves the method before the last line. The balance is assigned only when everything has already worked. `topUp` has the same shape, and `execute` validates the card, the page type, the page count and the confirmation before it calls either of them.

The two interfaces add to this. The command line saves the file only after `execute` returns, so a failed command never saves. The menu sets `unsaved` only after `execute` returns, and it clears the flag only after `Cards.save` succeeded, so a failed save keeps the changes marked as unsaved.

## Menu and command line

`Commands.execute(cards, words, confirmed)` takes a list of words and returns the message to print. The command line gets the words from its arguments. The menu asks questions and builds the same list, so choosing "Top up balance" and typing `2.50` ends in `execute(cards, ["topup", "123456789015", "2.50"], false)`. The `confirmed` flag is the answer to "pay now?". Only `pay` reads it.

## Questions you may be asked

### Why is the product a `long` in `multiply`?

A product of two 16-bit numbers can need 32 bits, which does not fit in a signed 32-bit `int`. With a `long` the full product exists, and `fit()` can report `OVERFLOW` instead of a wrapped number.

### Where is the "restore" in the restoring division?

In `remainder = remainder + b;` inside `if (remainder < 0)`. The subtraction was tried first, and when it went negative the divisor is added back.

### How do you get a remainder without `%`?

DIV returns it. The Luhn check, the split of bani into lei and cents, and the digits of the BCD conversion all use `Alu.execute(x, 10, Op.DIV).remainder` or the same with 100.

### What does `OVERFLOW` mean for MUL, and how is it detected?

The product is above 65535. The product is computed in a `long`, so the comparison with 65535 is exact.

### What is the difference between `OVERFLOW` and `UNDERFLOW`?

`OVERFLOW` is a result above 65535 from ADD or MUL. `UNDERFLOW` is a subtraction where `b` is larger than `a`.

### How do you keep the leading zeros of a balance?

`toBcd` always makes six groups, and `fromBcd` requires six. Card IDs are kept as strings, never as numbers, so a leading 0 in an ID stays.

### Why is doubling in Luhn written `digit + digit`?

The brief forbids the `*` operator anywhere in the submission. `OperatorRuleTest` checks the source for it.

### What happens when `cards.txt` is missing? What happens when one line is bad?

A missing or unreadable file stops the program with an error message. A bad line is skipped and reported with its line number, and the other cards load.

### Why do the menu and the command line share `Commands.execute`?

So they cannot disagree. A rule such as "reject zero" exists in one place.

### What stops a balance from passing 655.35 lei?

In `topUp` the ALU's ADD returns `OVERFLOW` for a sum above 65535, and the method throws before it assigns the new balance.

### What does `@CompileStatic` do?

It makes Groovy check types at compile time like Java, instead of looking up methods while the program runs.

### Why is only `Types.kt` in Kotlin?

Those five types are shorter in Kotlin. Nothing else in the program was clearly better in Kotlin, so the rest is Groovy.

### What do `<<` and `>>` do in `multiply`?

`<<` shifts a number left by one bit, which doubles it. `>>` shifts right by one bit, which halves it and drops the lowest bit, the one that was just looked at.

### Where are regular expressions used, and why not everywhere?

Where the code only asks whether some text has the right shape: an amount like `12.50`, a card ID of 12 digits, a group of four 0s and 1s, `color` or `colour`. `Pattern.compile("[0-9]{12}")` says "exactly twelve digits" in one line. The Luhn check and the BCD conversion stay as loops, because they calculate something and the brief wants that done with the ALU.

### Why are there start scripts next to the jar?

A double-clicked jar gets no terminal window on Windows, so there would be nowhere to draw the menu. The start scripts fix that without any Java code: Windows always opens a console for a `.bat` file, and macOS opens Terminal.app for a `.command` file. On Linux, `linux.sh` is run from a terminal. The script then runs `java -jar printing-terminal.jar` from its own folder.
