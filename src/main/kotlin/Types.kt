// Types.kt: the shared data types. It is the only Kotlin file, everything else is Groovy.
// Kotlin is used here because each type takes one line, fields are read-only unless marked var,
// and equals and toString are generated.
//
// How the pieces map to C:
//   enum class   like an enum in C, but the names are used with their type: Op.ADD, Status.OK
//   data class   like a struct. It also gets getters (getValue()), equals and toString for free.
//   val          a field that is set once, in the constructor, and cannot change afterwards
//   var          a field that can change
// Groovy reads these fields by plain name (result.value), which calls the generated getter.

// The four operations. Alu.execute takes one of these as its third argument.
enum class Op { ADD, SUB, MUL, DIV }

// How an ALU operation ended:
//   OK           the result is valid
//   OVERFLOW     the result is above 65535 (ADD or MUL)
//   UNDERFLOW    a subtraction would go below 0
//   DIV_BY_ZERO  the divisor was 0
//   INVALID      an operand was outside 0..65535
enum class Status { OK, OVERFLOW, UNDERFLOW, DIV_BY_ZERO, INVALID }

// What the ALU returns, like a struct returned in C. status is always set.
// value is the result (for DIV: the quotient). remainder is only used by DIV.
// The = 0 after value and remainder are default values, so AluResult(Status.OVERFLOW) is allowed.
// @JvmOverloads makes Kotlin generate those shorter constructors for Groovy and Java as well.
data class AluResult @JvmOverloads constructor(
    val status: Status,       // OK or the reason for failure
    val value: Int = 0,       // the result, or the quotient for DIV
    val remainder: Int = 0,   // only meaningful for DIV
)

// One prepaid card. The id is a String, not a number, so leading zeros are kept.
// The balance is a whole number of bani (100 bani = 1 leu), so no decimals and no floating point are needed.
// id never changes (val). balance changes on a top-up or a payment (var).
class Card(val id: String, var balance: Int)

// The one error type the program shows to the user, with a message such as "not enough credit".
// throw new UserError("...") is like returning an error code, except that it leaves every method
// at once until some caller catches it. Callers that expect failures catch it with try and catch.
// The part after the colon says that a UserError is a kind of Exception and passes the message on.
//
// Messages often repeat text from cards.txt or from the user. A file could hide terminal control sequences
// in that text (they start with the ESC character), which would change the screen or the window title when
// printed. So every character outside printable ASCII (codes 32 to 126) becomes a question mark first.
class UserError(message: String) : Exception(message.replace(Regex("[^\\x20-\\x7E]"), "?"))
