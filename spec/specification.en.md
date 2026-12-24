# Ixion language specification

[Русский](specification.ru.md) · [Getting started](../docs/en.md#setup-and-first-run) · [Syntax overview](grammar.ebnf)

Ixion is a statically typed language for the JVM. The compiler checks types
before the program runs. It can often infer a type from the expression itself.

```ixion
use <std>

def main() {
    let prices = [12, 7, 4]
    let mut total = 0
    for price : prices {
        total += price
    }
    std::println(total) // 23
}
```

The entry point is `main()`. Here `prices` has type `int[]`, and both `price`
and `total` have type `int`. Only the sum changes. The list stays intact.

[Names](#names-and-variables) · [Types](#types) · [Operators](#operators) ·
[Control flow](#control-flow) · [Functions](#functions) ·
[Lists](#lists-and-strings) · [Structs](#structs-and-tuples) ·
[Variants](#variants) · [case](#pattern-matching) · [Modules](#modules)

## Names and variables

Names start with a letter or `_`. Subsequent characters may also include
digits from `0` to `9`. Names are case-sensitive. A lone `_` discards a value
in a pattern. Keywords such as `let`, `type` and `return` are reserved.

Braces delimit blocks. Indentation helps readers follow the code.
Statements need no semicolons. A line break does not end an expression.
A `//` comment runs to the end of the line. A `/* ... */` comment can span lines.

- `let count = 3` gives a name to an initial value. Reassignment is an error.
- `let mut count: int = 3` allows reassignment within the same type.
  Both forms allow you to omit the type annotation.
- A local variable is visible from its declaration to the end of the block.
  Declaring the same variable twice in one block is an error. Types and values
  have separate namespaces.
- File-level bindings are immutable. So are function parameters, loop variables
  and names introduced by patterns.

## Types

| Type | Example | Meaning |
| --- | --- | --- |
| `int` | `42` | Signed 32-bit integer |
| `float` | `2.5` | 32-bit floating-point number |
| `double` | `2.5d` | 64-bit floating-point number |
| `bool` | `true`, `false` | Boolean |
| `char` | `'A'` | One UTF-16 code unit |
| `string` | `"Ixion"` | UTF-16 string |
| `unit` | `()` | The only value of this type |
| `never` | `std::panic("stop")` | No values. The call never returns normally |

In strings, `\n` stands for a newline, `\t` for a tab, `\"` for a double quote
and `\\` for a backslash.

Implicit numeric conversions follow `char → int → float → double`.
They can skip steps. Converting an `int` to a `float` can involve rounding.
Conversions in the opposite direction are never implicit.

`type Price = int` gives an existing type another name. An alias may appear
after its first use. A chain of aliases cannot refer back to itself.

`int | string` means either an integer or a string. The compiler flattens
nested unions and removes duplicates and `never`. An exact match takes priority.
If two numeric conversions fit and neither is an exact match, the compiler
rejects the expression.

`any` accepts any value. Use `case` to narrow its type before performing an
operation that requires a specific type.

```ixion
use <std>

def label(id: int | string): string {
    return case id {
        int n => "#" + n,
        string name => name,
    }
}

def main() {
    std::println(label(42))       // #42
    std::println(label("guest"))  // guest
}
```

## Operators

Rows run from highest to lowest precedence. Parentheses override the default
grouping. For example, `2 + 3 * 4` gives `14`, while `(2 + 3) * 4` gives `20`.

| Syntax | Operation |
| --- | --- |
| `f(x)` | Call |
| `xs[i]`, `n++`, `n--` | Index, increment or decrement |
| `p.x`, `-x`, `+x`, `!ok` | Field access, numeric sign, logical negation |
| `*`, `/`, `%` | Multiplication, division, remainder |
| `+`, `-` | Addition and subtraction. `+` also joins strings |
| `==`, `!=`, `<`, `<=`, `>`, `>=` | Comparison |
| `&&` | Logical AND |
| `||` | Logical OR |
| `^` | Exclusive OR |
| `with`, `=`, `+=`, `-=`, `*=`, `/=`, `%=`, `^=` | Copy with updated fields, assignment |

Arithmetic operators in the same row group from the left. Integer division
truncates toward zero. Integer division and remainder by zero fail at runtime.

`&&` skips the right operand if the left is `false`. For `||` the left must be
`true` to skip the right. `^` always evaluates both operands.

Assignment is a statement. `n += 2` means `n = n + 2`. The expression `n++`
returns the old value and increments the variable. Likewise, `n--` returns
the old value and decrements the variable.

Use `strings::equals` to compare string contents. Lists, tuples, structs and
enum values have no structural `==`. Compare individual elements or fields.

## Control flow

- `if test { ... } else if other { ... } else { ... }` runs the first matching
  branch. The final `else` is optional.
- `while test { ... }` checks the condition before each iteration.
  Both `if` and `while` require a `bool` condition.
- `for x : xs { ... }` evaluates `xs` once and visits the elements of a list
  or string in order. For integers, `std::range(2, 5)` yields `2`, `3`, `4`.

`if` controls execution. Use `case` to select a value for a variable.
See [loops.ix](../examples/loops.ix) for both kinds of loop.

## Functions

```ixion
use <std>

def twice[T](f: (T) => T, x: T): T {
    return f(f(x))
}

def main() {
    let mut step = 2
    let add: (int) => int = lambda (n) { return n + step }
    step = 10
    std::println(twice(add, 3)) // 7
}
```

`(int) => int` describes a function that takes one integer and returns an
integer. The lambda gets the type of `n` from this annotation. Without that
context, write the parameter type explicitly, as in `lambda (n: int) { return n + 1 }`.

A lambda captures the values of outer variables when it is created. This is
why `add` adds `2` both times. Captured names are immutable inside the lambda.

`twice` has one type parameter, `T`. Here the compiler infers `int` from the
arguments. The explicit call is `twice[int](add, 3)`. The body of a generic
function must work for every valid choice of `T`.

Parameters in a `def` require types. Arguments are positional and evaluated
from left to right. Functions may call themselves and functions declared later.
Overloads differ in parameter count or types. The result type alone cannot
distinguish two overloads.

A `def` with no result annotation returns `unit`. Its body may reach the end
or use `return ()`. For other result types, every path that completes normally
must return a value with `return`. This applies to lambdas too. The expression
after `return` is required and can start on the next line.

## Lists and strings

A list `T[]` has one element type. An empty list needs context, as in
`let ids: int[] = []`. An existing `int[]` cannot stand in for a `float[]`.
Numeric conversions on individual values do not change the type of a container.
Generic type arguments must also match exactly, as must the parameter and
result types of functions.

Indices are zero-based and have type `int`. Lists and strings handle indexing
differently.

| Expression | Result |
| --- | --- |
| `xs[i]` or `std::get(xs, i)` | `Option[T]`. Negative and other out-of-bounds indices give `Option::None` |
| `text[i]` | A string of length one. An out-of-bounds index fails at runtime |
| `std::len(xs)`, `std::len(text)` | Number of elements or UTF-16 code units |

Lists are immutable. Import `use <std>` for these operations.

| Call | Result |
| --- | --- |
| `std::append(xs, x)` | A new list with `x` at the end |
| `std::concat(xs, ys)` | Elements of `xs` followed by those of `ys` |
| `std::updated(xs, i, x)` | `Some` containing a new list with `x` at index `i`, or `None` if out of bounds |
| `std::map(xs, f)` | List of results of `f(x)` |
| `std::filter(xs, test)` | Elements for which `test(x)` returns `true` |
| `std::fold(xs, start, f)` | Starts with `start`, replaces the running total with `f(total, x)` at each step and returns the final total |

`map`, `filter` and `fold` call the function once per element in order.
On an empty list, the first two return an empty list and `fold` returns `start`.

## Structs and tuples

```ixion
use <std>

type Point = struct { x: int, y: int }

def main() {
    let p = Point(2, 5)
    let q = p with { x = p.y, y = p.x }
    let pair = (p.x, q.x)
    std::println(case pair { (a, b) => a + b }) // 7
}
```

The constructor takes values in field declaration order. `with` makes a copy
and preserves all unspecified fields. It evaluates the original struct once,
then evaluates the new field values in order. Here `p` keeps its coordinates
`(2, 5)` and `q` has coordinates `(5, 2)`. Assigning `p.x = 5` is an error.

A tuple holds values by position. Its type uses the same notation, as in
`(int, string)`. The comma matters. `(2,)` holds one element, `(2)` is a number
in parentheses and `()` has type `unit`.

## Variants

An `enum` lists all the forms a value can take. Each variant can carry its
own data. Omit parentheses for a variant without data.

```ixion
use <std>

type Delivery = enum { Pickup, Courier(address: string) }

def destination(order: Delivery): string {
    return case order {
        Delivery::Pickup => "Store",
        Delivery::Courier(address) => address,
    }
}

def main() {
    std::println(destination(Delivery::Courier("Oak St"))) // Oak St
}
```

Each `struct` or `enum` declaration creates a distinct type, even if all fields
match. A type can refer to itself, as in the [expression tree](../examples/expression_tree.ix).

The compiler automatically imports two generic types from
[prelude.ix](../src/main/ixion/stdlib/prelude.ix). Their names are reserved
in every module. [Import the helper functions separately](../docs/en.md#prelude-and-standard-library).

- `Option[T]` represents a value `Option::Some(x)` or its absence `Option::None`.
  Write `Option[int]::None` when the context leaves the type unclear.
- `Result[T, E]` represents success `Result::Ok(x)` or failure `Result::Err(e)`.
  The error has an explicit type `E`. The program decides how to handle it.

## Pattern matching

```ixion
use <std>

def firstPositive(xs: int[]): Option[int] {
    return case xs {
        [] => Option::None,
        [x, .._] if x > 0 => Option::Some(x),
        [_, ..rest] => firstPositive(rest),
    }
}

def main() {
    let found = firstPositive([-2, 0, 7])
    std::println(case found {
        Option::Some(n) => n,
        Option::None => 0,
    }) // 7
}
```

`case` evaluates its input once and tries branches from top to bottom.
When a pattern matches, the optional `if` condition runs. If it returns
`false`, matching continues. Only the first successful branch runs.

| Pattern | What it matches |
| --- | --- |
| `_`, `x` | Any value. The second pattern gives it a new name |
| `0`, `true`, `"ok"`, `()` | The specified value |
| `int n` | An `int` value bound to `n` |
| `Option::Some(0)` | A `Some` containing zero |
| `Point { x: a, y: b }` | A struct with coordinates bound to `a` and `b` |
| `(a, b)`, `[a, b]` | A tuple or list of exactly two elements |
| `[x, ..rest]` | A nonempty list. `rest` holds everything after the first element |

Patterns can nest. The remaining list elements go last, as `..rest` or `.._`.
A name in a pattern creates a local variable for the condition and body of
that branch. It can hide an outer name. Names cannot repeat within one pattern.

The compiler checks that every case is covered and each branch is reachable.
A guarded branch cannot guarantee coverage. Removing the last branch in
`firstPositive` would leave lists starting with zero or a negative number
unhandled. An `any` input requires a branch that accepts any value.

The result of a branch is the expression after `=>` or the last expression
in a block. A block without a final value yields `unit`. A `return` inside
a branch exits the nearest function or lambda. When inferring a common result
type, the compiler skips `never`, widens compatible numbers and can combine
distinct types with `|`.

## Modules

Each `.ix` file defines a module. Declarations are private to the file by
default. Use `pub` to export a function, type or variable. Types needed to
use a public signature must also be accessible.

In the [two-file example](../docs/en.md#working-with-modules),
`use <domain/pricing>` resolves the module from the project root. The last
path component qualifies the type `pricing::Price` and function `pricing::addTax`.
An exported variant uses the form `module::Type::Variant`.

Built-in modules use the same import syntax. In `std`, `print` writes a value
and `println` adds a newline. The `strings` module provides text operations.
Other examples cover [JSON](../examples/json_config.ix),
[HTTP clients](../examples/http.ix), [HTTP servers](../examples/server.ix)
and [async](../examples/async.ix).
