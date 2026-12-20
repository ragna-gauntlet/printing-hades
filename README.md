# Prepaid Printing Terminal

![Visitor counter](https://count.getloli.com/@Prepaid%20Printing%20Terminal?theme=booru-helltaker&padding=3&offset=0&align=top&scale=1&pixelated=1&darkmode=auto)

The Prepaid Printing Terminal is a console application for a printing centre, developed for the Computer Architecture software project. Customers use prepaid cards to check their balance, add credit, estimate the cost of a print job and pay for printing. Card data is loaded from a plain text file, `cards.txt`, in which every balance is stored as binary-coded decimal (BCD). All arithmetic on balances is carried out by a small software ALU that works on 16-bit unsigned operands and implements multiplication by shift-and-add and division by restoring division, rather than relying on the language's built-in operators.

The application offers two ways of working. An interactive, colour menu is intended for people standing at the terminal, while a command-line interface allows the same operations to be run from scripts or for quick testing.

|            |                                               |
| ---------- | --------------------------------------------- |
| Student    | Muhsin Can BERBER                             |
| Group      | 121IEC                                        |
| Language   | Groovy 5.1 and Kotlin 2.5, running on Java 25 |
| Build tool | Gradle 9.8 (wrapper included)                 |
| License    | GPL-3.0                                       |

![Main menu](docs/screen-main.svg)

## Demo

The three recordings below play directly on this page. Clicking one opens it in the asciinema player, where it can be paused, rewound and copied from like real terminal text.

The menu, with every feature: adding a card, selecting one, checking the balance, estimating a job, the maximum number of pages, a cancelled and a confirmed payment, a refused and an accepted top-up, saving, and leaving with unsaved changes.

[![The menu](docs/demo-menu.svg)](https://asciinema.org/a/YzfXlVjj0wgBIBhl)

The command line, running every command, including the overflow cases, a file with invalid records and a missing file:

[![The command line](docs/demo-cli.svg)](https://asciinema.org/a/jOsBZZaYzG2h3YgA)

The test suite, with all 66 tests passing:

[![The tests](docs/demo-tests.svg)](https://asciinema.org/a/JbNaLrkkJpzoNojv)

The original recordings are in `docs/` as `.cast` files and can be replayed in a terminal with `asciinema play docs/demo-menu.cast`.

## Contents

1. [Building and running](#building-and-running)
2. [Using the menu](#using-the-menu)
3. [Using the command line](#using-the-command-line)
4. [The cards file](#the-cards-file)
5. [Module organisation](#module-organisation)
6. [The ALU](#the-alu)
7. [Colour palette and accessibility](#colour-palette-and-accessibility)
8. [Testing](#testing)
9. [Continuous integration](#continuous-integration)
10. [Problems encountered and solutions](#problems-encountered-and-solutions)
11. [Known limitations](#known-limitations)
12. [Tools used](#tools-used)
13. [External resources and assistance](#external-resources-and-assistance)
14. [License](#license)

## Building and running

### Requirements

The project is built with the Gradle wrapper, which is included in the repository, so Gradle itself does not need to be installed. The wrapper requires Java 17 or newer to start. If Java 25 is not available on the machine, Gradle downloads it automatically the first time the project is built, which requires an internet connection.

### Building from source

The following commands compile the program, run the full test suite and package the application:

```
./gradlew build         # compile, run the 66 tests and the CodeNarc checks, and build the jar
./gradlew installDist   # install the program into build/install/printing-terminal
```

Once installed, the menu is started with:

```
build/install/printing-terminal/bin/printing-terminal
```

On Windows, use `gradlew.bat` in place of `./gradlew`, and start the program with `build\install\printing-terminal\bin\printing-terminal.bat`. On Linux or macOS, if the wrapper cannot be executed after unpacking, run `chmod +x gradlew` first.

During development it is often more convenient to run the program directly through Gradle. `./gradlew --quiet run` opens the menu, and `./gradlew --quiet run --args="balance card1"` runs a single command.

The program always reads `cards.txt` from the folder it is started in. To work with a different file, pass `--file other.txt` as the first argument.

The menu uses 24-bit colour, which is supported by Windows Terminal, iTerm2, GNOME Terminal, the VS Code terminal and macOS Terminal.app from macOS 26 onwards. It should be run in a real terminal window rather than in the output pane of an IDE; the IntelliJ run window, for instance, does not display it correctly.

### Running without Gradle

For people who only want to use the program, the build also prepares a ready-to-run folder, `build/standalone`, which contains everything needed without Gradle or the source code:

```
printing-terminal.jar   the program, with Groovy and Kotlin included, so it runs on its own
windows.bat             double-click to start on Windows
macos.command           double-click to start on macOS
linux.sh                run ./linux.sh in a terminal on Linux
install-java.bat        installs Java with winget on Windows, if it is missing
cards.txt               a copy of the sample data
```

To start the program, double-click the start file for your operating system. Windows automatically opens a console window for a `.bat` file, and macOS opens Terminal.app for a `.command` file, so the program itself does not need any code to create a window. On Windows 11 the console is Windows Terminal. On Linux, run `./linux.sh` from a terminal, or double-click it and choose "Run in Terminal" if the file manager offers that option.

The program requires Java 25 or newer. If Windows reports that `java` is not recognised, double-click `install-java.bat`. It uses winget, which is included with Windows 10 and 11, to install Amazon Corretto 27, the most recent Java release at the time of writing. After the installation, close the window and start `windows.bat` again so that the new Java is picked up. On macOS and Linux, any Java 25 or newer can be used, for example Corretto from corretto.aws.

The scripts are kept in `src/standalone` and copied next to the jar on every build. Because they start the program from their own folder, the program always uses the `cards.txt` that sits next to them. Note that each build replaces that copy of `cards.txt`, so the folder should be moved elsewhere before it is used with real balances. The jar also accepts the same commands as the start script, for example `java -jar printing-terminal.jar balance card1`.

## Using the menu

The menu is operated by typing the number of an option and pressing Enter.

The main menu offers "List available cards", "Select a card", "Add a new card", "Save changes" and "Exit". Selecting a card opens the card menu, which shows the selected card's identifier and current balance at the top of the screen and offers "Display balance", "Top up balance", "Estimate printing cost", "Show maximum affordable pages", "Pay for printing" and "Return to main menu". Returning to the main menu allows another card to be selected.

The following rules apply to the input:

- A card can be selected either by its 12-digit identifier or by an alias such as `card1` or `card2`. Aliases follow the order of the cards in the file and are only a convenience; the identifiers stored in `cards.txt` are never changed.
- Top-ups accept a positive amount in lei with at most two decimal places, for example `12.50`.
- The page types are `bw` (0.25 lei per page) and `color` (1.50 lei per page), and page counts range from 1 to 65535.
- Before a payment is made, the price is shown and the user is asked to confirm with `y` or `n`. Nothing is charged unless the answer is `y`.
- When leaving the program with unsaved changes, the user can choose to save, discard or cancel. If saving fails, the reason is shown and the changes remain in memory, still marked as unsaved.

Every message on the screen begins with a coloured label that also contains a word: `OK` when an action was completed, `Note` for information, and `Error` when an action was refused. An action that is refused or cancelled never changes a balance.

![A payment](docs/screen-pay.svg)
![An error](docs/screen-error.svg)

## Using the command line

When the program is started with a command, it performs that single command and exits, instead of opening the menu:

```
printing-terminal [--file cards.txt] <command>

list                                         show all cards
balance  <card>                              show a balance
topup    <card> <amount>                     add credit, for example 2.50
estimate <bw|color> <pages>                  price of a print job
maxpages <card> <bw|color>                   pages the balance can pay for
pay      <card> <bw|color> <pages> --yes     pay for a print job
add      <12-digit-id>                       add a card with a zero balance
help                                         show this list
```

Without `--yes`, the `pay` command only reports the price and changes nothing, which serves as the confirmation step on the command line. Commands that change data save `cards.txt` before the program exits. Errors are written to standard error and the program ends with exit code 1, so scripts can detect a failure.

The reference case from the project brief looks like this:

```
$ printing-terminal maxpages card2 color
Up to 8 color pages. Left over: 0.50 lei
$ printing-terminal pay card2 color 3 --yes
Paid 4.50 lei for 3 color pages. New balance: 8.00 lei
$ printing-terminal topup card2 2.50
Topped up 2.50 lei. New balance: 10.50 lei
```

## The cards file

Each line of `cards.txt` describes one card: a 12-digit identifier, a semicolon, and the balance as six BCD digits, each written as a group of four bits.

```
# CARD_ID;BALANCE_BCD
123456789015;0000 0000 0101 0000 0000 0000
```

The balance in this example is the six digits 0 0 5 0 0 0, which is 5000 bani or 50.00 lei. Identifiers are kept as text rather than numbers, so leading zeros are preserved. Blank lines and lines beginning with `#` are ignored.

When the file is loaded, every record is validated. A record is skipped, and reported together with its line number and the reason, if the identifier is not exactly 12 digits, fails the Luhn check, or repeats an identifier that has already been loaded, or if a BCD group is not a valid digit from 0 to 9, or the balance exceeds 65535 bani. When an identifier appears more than once, only its first valid record is kept. The file `samples/invalid-cards.txt` contains one example of each kind of error and can be tried with `printing-terminal --file samples/invalid-cards.txt list`. If the file is missing or cannot be read at all, the program displays an error message and stops.

When the cards are saved, the whole file is rewritten in the same format, always with six BCD digits per balance.

## Module organisation

The program is divided into modules along the lines suggested in the brief: the interface, file handling, card validation, representation conversion and the ALU.

```
src/main/groovy/
  Main.groovy       entry point: starts the menu, or runs a single command
  Tui.groovy        interface: the menu, its screens, colours and prompts
  Commands.groovy   every user action (top up, pay, estimate, ...), shared by the menu and the command line
  Cards.groovy      file handling: reading and writing cards.txt, finding and adding cards
  Luhn.groovy       card validation: the Luhn check
  Convert.groovy    representation conversion: BCD and binary, lei text, amounts and page counts
  Alu.groovy        the ALU: execute(), multiply() and divide()
src/main/kotlin/
  Types.kt          the shared data types: Op, Status, AluResult, Card and UserError
src/test/groovy/    the tests
src/standalone/     the start scripts and install-java.bat, copied next to the jar by the build
config/codenarc/    the CodeNarc rules
config/groovydoc/   the front page of the code documentation, and the style for the online README
docs/               screenshots and the colour palette material
samples/            a cards file with one invalid line for each kind of error
```

The modules are arranged in layers. Each file only uses the files below it in the order Main, Tui, Commands, Cards, Luhn, Convert, Alu, so the ALU depends on nothing else and can be understood and tested on its own.

Almost all of the code is written in Groovy (691 lines, not counting comments and blank lines). It deliberately follows a plain, Java-like style with explicit types, semicolons and `@CompileStatic`, so that it reads much like C and the compiler checks every type. Kotlin is used only for the five small data types in `Types.kt` (9 lines), because it can declare each of them in a single line with read-only fields and generated `equals` and `toString` methods. Gradle compiles the Kotlin code first, so that the Groovy code can use those types.

An important design decision is that the menu and the command line share all of their logic. Both turn the user's input into a list of words, such as `["topup", "card1", "2.50"]`, and pass it to `Commands.execute`. Every method in `Commands` follows the same rule: it performs all checks first and changes the card last. As a result, any error is raised before a balance is touched, and a failed or cancelled operation can never leave a card in a changed state.

### Code documentation

Every class and method carries a documentation comment explaining what it does and why, including worked examples such as the multiplication trace. Groovydoc turns these comments into a set of web pages: run `./gradlew groovydoc` and open `build/docs/groovydoc/index.html` in a browser. The pages are intended as a study guide and are also suitable for presenting the code. They are published online by the GitHub Pages workflow described below, together with HTML versions of this README and the walkthrough. The front page of the documentation, `config/groovydoc/overview.html`, links to both and suggests an order in which to read the classes.

The HTML versions of the README and the walkthrough are produced by pandoc, a widely used document converter, and styled by `config/groovydoc/markdown.css`. This happens automatically in the Pages workflow, so pandoc is not required to build or use the project. To produce the same pages locally, install pandoc (for example with `winget install JohnMacFarlane.Pandoc` or `choco install pandoc`) and run the following after `./gradlew groovydoc`:

```
pandoc README.md -f gfm --standalone --css markdown.css -o build/docs/groovydoc/readme.html
pandoc WALKTHROUGH.md -f gfm --standalone --css markdown.css -o build/docs/groovydoc/walkthrough.html
cp config/groovydoc/markdown.css build/docs/groovydoc/
cp -r docs build/docs/groovydoc/docs
```

`WALKTHROUGH.md` complements the documentation with a file-by-file explanation of the code and complete traces of the multiplication and division algorithms.

## The ALU

### Interface and result format

The ALU has a single entry point, `Alu.execute(int a, int b, Op op)`, which takes two operands and an operation selector. All arithmetic on card balances is routed through it. The selector `Op` is an enumeration with the values `ADD`, `SUB`, `MUL` and `DIV`, so an unknown operation cannot be passed in by mistake.

The result is an `AluResult` with three fields:

| Field | Meaning |
|---|---|
| `status` | `OK`, `OVERFLOW`, `UNDERFLOW`, `DIV_BY_ZERO` or `INVALID` |
| `value` | the result of the operation, or the quotient for DIV |
| `remainder` | the remainder, used by DIV only |

The ALU never throws an exception. Any problem is reported through `status`, in the same way that a hardware ALU sets flags, and the calling code decides how to respond. `INVALID` is returned when an operand lies outside the range 0 to 65535, and also by the `default` branch of the selector switch.

### Register widths and numeric limits

- The operands, `value` and `remainder` are 16-bit unsigned numbers in the range 0 to 65535. They are held in a Java `int`, and the ALU checks the range itself.
- ADD computes the sum in a 64-bit `long`, so that a sum such as 65535 + 65535 is detected as `OVERFLOW` instead of silently wrapping around.
- SUB returns `UNDERFLOW` whenever `b` is larger than `a`, because the operands are unsigned.
- MUL is implemented in `Alu.multiply` using shift-and-add. The multiplicand and the product are held in `long` registers, because the product of two 16-bit numbers can require 32 bits. Any product above 65535 is reported as `OVERFLOW`.
- DIV is implemented in `Alu.divide` as restoring division over the 16 bits of the dividend. The remainder register is an `int`, since it needs 17 bits plus a sign bit during the trial subtraction. Division by zero is reported as `DIV_BY_ZERO`.
- Balances are stored as whole numbers of bani (100 bani = 1 leu), and the application limit is 65535 bani, which is 655.35 lei. Top-ups that would exceed this limit, and print jobs that would cost more than it, are refused.

### Arithmetic restrictions

The brief does not allow the multiplication, division or remainder operators (`*`, `/` and `%`) anywhere in the submitted code. Doubling in the Luhn check is therefore done by addition, multiplication by ten and by a tariff uses the ALU's MUL, and every remainder, including the final step of the Luhn check and the split of bani into lei and cents, is obtained from the ALU's DIV. To guarantee that the rule is never broken by accident, `OperatorRuleTest` scans every source file, ignores comments and strings, and fails the build if any of the three characters remains in the code.

## Colour palette and accessibility

| Role | Colour | Original | Off-white text on it |
|---|---|---|---|
| Title band and `Note` | plum `#6B3945` | `#733F52` | 8.14 : 1 |
| `OK` | teal `#3A6173` | `#486773` | 5.96 : 1 |
| `Error` | brick `#B34D4B` | `#A64949` | 4.58 : 1 |
| Screen background | near-black `#0D0D0D` | same | |
| Text | off-white `#F0F2F2` | same | 17.3 : 1 on the background |

The three accent colours are only ever used as filled labels behind off-white text. The WCAG accessibility guidelines recommend a contrast ratio of at least 4.5 : 1 for normal text, and all three labels meet that level.

### Where the colours come from

We used Adobe Color (color.adobe.com), a free tool from Adobe, for two things: finding a palette that looks good, and making sure people with colour blindness don't have to tell apart colours that look too similar to them. Its accessibility tab shows the swatches the way people with protanopia, deuteranopia or tritanopia see them, and flags the ones that could be confused. The theme is called "My Color Theme", and the export from Adobe Color is shown below. It is stored as a lossless WebP file, `docs/adobe-color-export.webp`, which has exactly the same pixels as the original export at about a third of its size.

![The Adobe Color theme](docs/adobe-color-export.webp)

In terms of hue, the brick (0 degrees) and the plum (338 degrees) are neighbours on the colour wheel, the teal (197 degrees) sits almost opposite the brick, and the remaining two colours are a near-white and a near-black.

### Colour-blindness check

As a second check, independent of Adobe Color, the three accent colours were run through a simulation of colour vision deficiency (Machado, Oliveira and Fernandes, 2009, at full severity, as implemented in the Python package colorspacious). The difference between each pair of colours was then measured with CIEDE2000, a standard measure of perceived colour difference in which a value of about 2 is the smallest difference people notice between adjacent colours, and values above 10 look clearly different. The greyscale row considers lightness only.

The table shows the smallest difference between any two of the three accent colours:

| Vision | Original | Adjusted |
|---|---|---|
| Normal | 15.2 | 18.1 |
| Protanopia | 10.2 | 13.0 |
| Deuteranopia | 11.6 | 17.8 |
| Tritanopia | 12.4 | 16.8 |
| Greyscale | 1.4 | 6.5 |

The check revealed two weak spots in the original palette. The teal and the brick have almost the same lightness (L* 41.7 and 43.3), so in greyscale they appeared as nearly the same grey, and under protanopia the plum and the teal were only 10.2 apart. A small search over lightness, saturation and hue found the closest colours that fix both issues while keeping the contrast of the label text at 4.5 : 1 or better. Each accent colour moved by only 3 to 4 CIEDE2000 units: the plum from `#733F52` to `#6B3945`, the teal from `#486773` to `#3A6173`, and the brick from `#A64949` to `#B34D4B`. The two neutral colours did not change.

![Palette under colour-vision simulations](docs/palette-check.webp)

In addition, colour is never the only way information is conveyed. Each label contains a word (`Note`, `OK`, `Error`), menu items are numbered, and the unsaved state is written out as `yes` or `no`. The simulation script is not part of the repository, because it uses multiplication and division, which the brief forbids in the submission. The check can be repeated in Adobe Color by entering the five hex values into the colour-blindness tool on its accessibility tab.

## Testing

The project contains 66 automated tests, and all of them pass.

### Running the tests

```
./gradlew test                                  # run all the tests
./gradlew test --tests AluTest                  # run one test class
./gradlew test --tests AluTest.divisionByZero   # run a single test
./gradlew build                                 # run the tests, CodeNarc, and build the jar
```

On Windows, use `gradlew.bat` instead of `./gradlew`. When all tests pass, Gradle reports `BUILD SUCCESSFUL`. If a test fails, the build stops and prints the name of the test and the reason. A full HTML report, listing every test with its result, is written to `build/reports/tests/test/index.html`.

### How the tests work

The tests are located in `src/test/groovy`. There is one test class for each part of the program (`AluTest`, `ConvertTest`, `LuhnTest`, `CardsTest`, `CommandsTest`, `MainTest` and `TuiTest`), together with two classes for special checks. They are written with JUnit, the standard testing library for Java: each method marked with `@Test` is an individual test, and JUnit runs all of them and reports any that fail.

Each test calls the real program code and verifies the result with an `assert` statement, for example `assert Alu.execute(13, 11, Op.MUL).value == 143`. When an assertion fails, Groovy prints the value of every part of the expression, which usually makes the cause of the failure clear without the need for a debugger.

A few helpers and special tests are worth describing:

- `TestSupport.errorOf { ... }` runs a piece of code and returns the error message it produced, or `null` if it succeeded. This allows a test to check both that an invalid operation is refused and that the message explains why.
- Tests that need a cards file create a temporary one with `TestSupport.fileWith(...)`, so the real `cards.txt` is never modified by the tests.
- `TuiTest` exercises the real menu. It supplies simulated key presses through `System.setIn`, captures everything the menu prints through `System.setOut`, and then checks both the output and the saved file.
- `OperatorRuleTest` does not test behaviour. Instead, it reads every source file and fails if a `*`, `/` or `%` operator is found, which guarantees that the arithmetic restrictions of the brief are respected.
- `SafetyTest` verifies that terminal control codes hidden inside `cards.txt` can never reach the screen.

Every test is preceded by a comment stating which point of the brief it covers.

### Static analysis

In addition to the tests, `./gradlew build` runs CodeNarc, a static analysis tool for Groovy that examines the source code for likely mistakes such as empty catch blocks, unused variables or unused imports. If CodeNarc finds a problem, the build fails, and the report in `build/reports/codenarc/main.html` (or `test.html` for the tests) shows the file, the line and the rule involved. The selected rules are listed in `config/codenarc/codenarc.xml`. CodeNarc's style rules are disabled on purpose, because they would replace the explicit, Java-like style of the code with Groovy shortcuts that are harder to read.

### Test results

The table below maps each of the minimum test cases required by the brief to the tests that cover it. All of these tests pass.

| Check from the brief | Test |
|---|---|
| Valid records | `CardsTest.validRecordsAreLoaded` |
| Invalid BCD digit | `CardsTest.invalidBcdDigitIsSkippedWithItsLineNumber`, `ConvertTest.invalidBcdDigitIsRejected` |
| Failed Luhn check | `CardsTest.failedLuhnCheckIsSkipped`, `LuhnTest` |
| Duplicate identifier | `CardsTest.duplicateIdKeepsTheFirstValidRecord` |
| Missing file | `CardsTest.missingFileStopsLoading` |
| Zero operands | `AluTest.zeroOperands` |
| Multiplication by one | `AluTest.multiplicationByOne` |
| Nonzero remainder | `AluTest.divisionWithNonZeroRemainder` |
| Division by zero | `AluTest.divisionByZero` |
| ADD and MUL overflow | `AluTest.additionOverflow`, `AluTest.multiplicationOverflow` |
| SUB underflow | `AluTest.subtractionUnderflow` |
| Exact funds | `CommandsTest.payingWithExactFundsLeavesZero` |
| Insufficient funds | `CommandsTest.insufficientFundsIsRejectedAndKeepsTheBalance` |
| Cancelled payment | `TuiTest.aCancelledPaymentChangesNothing`, `CommandsTest.aPaymentThatIsNotConfirmedChangesNothing` |
| Invalid top-up | `CommandsTest.invalidTopUpsAreRejectedAndKeepTheBalance` |
| Maximum balance | `CommandsTest.theBalanceStopsAtTheLimit` |
| Add a card, reject a duplicate | `CardsTest.addingACard`, `CardsTest.addingBadOrDuplicateCardsIsRejectedAndChangesNothing` |
| Save and reload | `CardsTest.saveThenLoadGivesTheSameCards`, `TuiTest.aConfirmedPaymentIsSavedWhenLeaving` |
| BCD to binary to BCD, leading zeros | `ConvertTest.roundTripKeepsAllSixDigitsIncludingLeadingZeros` |
| Reference case (1250 bani, 8 pages, 3 colour pages, top-up of 2.50) | `CommandsTest.referenceCaseFromTheBrief` |

## Continuous integration

The repository includes several GitHub configuration files that automate building, testing and publishing:

- `.github/workflows/build.yml` runs on every push and pull request. It executes `./gradlew build`, which compiles the code and runs the tests and CodeNarc, then runs one real command and keeps the packaged program as a downloadable artifact. If the build fails, the test and CodeNarc reports are kept as well.
- `.github/workflows/release.yml` runs when a tag beginning with `v` is pushed, for example `git tag v1.0` followed by `git push origin v1.0`. It builds the program, creates a GitHub release and attaches the ready-to-run folder from `build/standalone` as `printing-terminal-v1.0.zip`, so the program can be downloaded, unzipped and started by double-clicking. GitHub adds the source code as a .zip and a .tar.gz to every release by itself.
- `.github/workflows/pages.yml` generates the Groovydoc pages on every push to `main`, converts this README and the walkthrough to HTML with pandoc, and publishes everything together with GitHub Pages. This requires a one-time setting on GitHub: Settings, Pages, Source: GitHub Actions.
- `.github/dependabot.yml` asks Dependabot to open weekly pull requests that update the Gradle dependencies and the versions of the GitHub Actions.
- `.gitignore` keeps build output and editor files out of the repository, and `.gitattributes` makes sure the shell scripts keep LF line endings and the batch files keep CRLF, as each operating system requires.

## Problems encountered and solutions

The following problems came up during development, together with the solutions that were adopted.

- Products wider than 32 bits. The product of two 16-bit numbers does not always fit in a signed 32-bit `int`; for example, 65535 times 65535 is 4,294,836,225. `multiply` therefore keeps the multiplicand and the product in `long` registers, and the helper `fit()` reports anything above 65535 as `OVERFLOW`.
- Characters in Groovy. Groovy treats `'0'` as a string rather than a character, so the C idiom `c - '0'` does not compile under `@CompileStatic`. `Convert.codeAt(text, i)` returns a character's code as an `int`, and `Convert.ZERO` holds the code of the digit 0, which is 48.
- Luhn without `*` and `%`. Because the multiplication operator is not allowed, the Luhn check doubles a digit by adding it to itself, and because the remainder operator is not allowed, it takes the remainder of the ALU's DIV to test whether the total is a multiple of 10.
- Operator precedence. In Groovy and Java, as in C, `&` has lower precedence than `==`, so `multiplier & 1 == 1` is a type error. The code always writes `(multiplier & 1) == 1`.
- Indistinguishable colours. The first palette check showed the teal and the brick turning into almost the same grey. The colour section above describes how this was fixed.
- Non-ASCII output. Characters outside ASCII appear as `?` when the console is not set to UTF-8, which happened with a table border drawn in box-drawing characters. All program output is now plain ASCII.
- Kotlin and Groovy together. Kotlin and Groovy are compiled by separate Gradle tasks, and by default the Groovy compiler cannot see the Kotlin classes. `build.gradle` makes `compileGroovy` run after `compileKotlin` and adds the Kotlin output folder to its classpath.
- "No main manifest attribute". Double-clicking the jar in `build/libs` produced this error, because that jar names no main class and does not contain the Groovy runtime. The `standaloneJar` task in `build.gradle` builds a second jar that contains everything and names `Main` as its main class.
- No console window on double-click. On Windows a double-clicked jar is started with `javaw`, which opens no window, so the menu had nowhere to appear. A first solution opened a terminal from Java, but it needed about 130 lines of code and a check on folder names, since a terminal could interpret certain characters in a path as a command. It was replaced by small start scripts, because Windows opens a console for a `.bat` file and macOS opens Terminal.app for a `.command` file by themselves.
- Regular expressions and the operator rule. Groovy allows a regular expression to be written as `/[0-9]+/`, but `OperatorRuleTest` would count those slashes as division. The patterns are therefore written as ordinary strings and passed to `Pattern.compile`.
- Hidden control codes. Error messages repeat text from `cards.txt`, and a crafted file could hide terminal escape codes in that text. `UserError` replaces every character that is not printable ASCII with `?`, so such codes never reach the screen.

## Known limitations

- The menu requires a terminal with 24-bit colour. The classic Windows console window (conhost.exe) prints the colour codes as text unless VT support is enabled, so Windows Terminal should be used. Terminal.app before macOS 26 shows incorrect colours.
- Saving rewrites the whole file, so comments and rejected lines in `cards.txt` are not preserved.
- Aliases are based on the position of a card in the file, so `card2` may refer to a different card after the file has been edited.
- Amounts must use a dot as the decimal separator; `12,50` is rejected.
- There is no file locking, so two instances of the program saving at the same time could overwrite each other's changes.
- Pressing Ctrl-D in the menu ends the program without asking about unsaved changes.

## Tools used

The following tools were used to write, build, test, document and present the project.

Development

- IntelliJ IDEA, the editor used to write and run the code. The menu is not shown correctly in its run window, so it was tested in a real terminal.
- Java 25 (Eclipse Temurin), the platform the program runs on. Amazon Corretto 27 is the Java installed by `install-java.bat`.
- Groovy 5.1 for almost all of the code, and Kotlin 2.5 for the data types in `Types.kt`.
- Gradle 9.8 with the Gradle wrapper, to compile, test and package the program, with the foojay toolchain plugin to download Java 25 when it is missing.
- Git, to keep the history of the project, and the GitHub CLI (`gh`), to create the repository and publish it.

Testing and code quality

- JUnit 6, the test framework that runs the 66 tests.
- CodeNarc, the static analysis tool that checks the Groovy code on every build.

Documentation

- Groovydoc, which turns the documentation comments into the code documentation pages.
- pandoc, which turns this README and the walkthrough into web pages for GitHub Pages.
- Obsidian, used to write and preview the Markdown files.

Automation

- GitHub Actions, which builds and tests every push, creates releases and publishes the documentation.
- GitHub Pages, which hosts the documentation.
- Dependabot, which proposes updates of the dependencies and the actions.

Running the program

- Windows Terminal, macOS Terminal.app and Linux terminals, which display the 24-bit colour menu.
- winget, the Windows package manager used by `install-java.bat`.

Design

- Adobe Color, to design the colour palette and check it for colour blindness.
- The Python package colorspacious, for the second colour-blindness check.
- Moe Counter, for the visitor counter at the top of this file.

Recordings

- asciinema, to record the demos in the terminal and host them on asciinema.org.
- expect, to type the input into the program at a steady pace during the recordings.
- svg-term-cli, to turn the recordings into the SVG images in this file: the three animated demos and the three still screenshots of the menu.
- Nix on NixOS under WSL, to provide all of the above without installing them permanently.

Only things that run in a terminal were recorded with asciinema. The palette check and the Adobe Color export are the original images, stored in lossless WebP format, which keeps every pixel while making the files much smaller.

## External resources and assistance

The following external resources were used in this project:

- Luhn algorithm, Wikipedia: https://en.wikipedia.org/wiki/Luhn_algorithm (reference [1] of the brief)
- H. P. Luhn, *Computer for Verifying Numbers*, US Patent 2,950,048, 23 August 1960 (reference [2] of the brief)
- Adobe Color (color.adobe.com), used to create the colour palette and for its colour-blindness check
- G. M. Machado, M. M. Oliveira and L. A. F. Fernandes, "A Physiologically-based Model for Simulation of Color Vision Deficiency", IEEE Transactions on Visualization and Computer Graphics, 2009, and its implementation in the Python package colorspacious, used for the second colour-blindness check
- CIEDE2000 colour difference and the WCAG contrast guidelines, used to measure the palette
- The documentation of Groovy, Kotlin, Gradle, JUnit, CodeNarc and pandoc
- Moe Counter (count.getloli.com), used for the visitor counter at the top of this file

Ai used for setting up Github Actions, help with gradle, the tests, Pandoc, CodeNarc, and helping me understand certain concepts, and fix really persistent problems I could not wrap my head around. Formatting the readme with markdown features, and the colorblindness test

## License

This project is released under the GNU General Public License, version 3.0. The full text of the license can be found in `LICENSE`.
