# Getting started with Ixion

[Русский](ru.md) · [Language specification](../spec/specification.en.md) · [Example programs](../examples/)

Start by printing a line in the terminal. By the end of this guide you’ll
have a program that keeps a list of tasks and shows what’s left to do.

[Setup](#setup-and-first-run) · [Variables](#variables-and-conditions) ·
[Functions](#functions-and-loops) · [Lists](#lists-and-option) · [Data types](#modeling-data) ·
[Lambdas](#functions-as-values) · [Modules](#working-with-modules) ·
[Project](#a-task-list) · [Troubleshooting](#troubleshooting)

## Setup and first run

Install JDK 21 and [get the Ixion source code](../README.md#build-from-source).
Open a terminal in the directory containing `gradlew`. Check that
`java -version` and `javac -version` both report version 21.

Create a file named `hello.ix` next to `gradlew`.

<!-- ixion-example: hello -->
```ixion
use <std>

def main() {
    std::println("Hello, Ixion!")
}
```

Output:

```text
Hello, Ixion!
```

On macOS or Linux, run the program from your terminal.

```sh
./gradlew -q -I docs/run-ixion.gradle runIxion --args="hello.ix"
```

On Windows, use PowerShell.

```powershell
.\gradlew.bat -q -I docs/run-ixion.gradle runIxion --args="hello.ix"
```

The included Gradle wrapper downloads dependencies on the first run. The [launch script](run-ixion.gradle)
builds the compiler and runs your program.

Ixion runs on the JVM. Execution begins in `main`. The line `use <std>`
imports the standard module. Its `println` function prints the text and a newline.

For each example, replace the contents of `hello.ix` and run the same command.
To inspect the generated Java source, use
`--args="--java --compile-only hello.ix"` and open the `.out` directory.

## Variables and conditions

Suppose you have three tasks and you’ve finished one. How many are left?

<!-- ixion-example: bindings -->
```ixion
use <std>

def main() {
    let total = 3
    let mut done = 0
    done += 1
    std::println(total - done)
}
```

Output:

```text
2
```

`let` gives a value a name. Here `total` stays at three.
The counter `done` changes, so it needs `let mut`.
Writing `done += 1` is shorthand for `done = done + 1`.

The compiler infers the type from the value. You can also spell it out,
as in `let total: int = 3`. If you assign a string to the counter, the
compiler reports the error before the program runs.

| Value | Type | Example use |
| --- | --- | --- |
| `3` | `int` | Number of tasks |
| `1.5`, `1.5d` | `float`, `double` | Time in hours |
| `true`, `false` | `bool` | Whether a task is complete |
| `'A'` | `char` | A single letter |
| `"Buy bread"` | `string` | Task title |

Now print a message based on how many tasks are complete.

<!-- ixion-example: conditions -->
```ixion
use <std>

def main() {
    let total = 3
    let done = 1
    if done == total {
        std::println("Done")
    } else {
        std::println("In progress")
    }
}
```

Output:

```text
In progress
```

Change `done` to `3`. The condition `done == total` becomes true and the first
branch runs. Combine conditions with `&&` (and), `||` (or) and `!` (not).

## Functions and loops

Put the calculation in a function so you can reuse it for two different lists.

<!-- ixion-example: functions -->
```ixion
use <std>

def remaining(total: int, done: int): int {
    return total - done
}

def main() {
    std::println(remaining(3, 1))
    std::println(remaining(5, 5))
}
```

Output:

```text
2
0
```

Each parameter has a type. The type after the closing parenthesis describes
the result. `return` sends the value back to the caller and exits the function.
Omit the result type, as in `main`, and the function returns `unit`. It can
simply reach the end of its body.

A `for` loop visits each element in order. Use it to print the task titles.

<!-- ixion-example: for -->
```ixion
use <std>

def main() {
    for title : ["Buy bread", "Water the plants"] {
        std::println(title)
    }
}
```

Output:

```text
Buy bread
Water the plants
```

Use `while` to repeat an action as long as a condition holds.
The check happens before each step, so the countdown stops before printing zero.

<!-- ixion-example: while -->
```ixion
use <std>

def main() {
    let mut left = 3
    while left > 0 {
        std::println(left)
        left -= 1
    }
}
```

Output:

```text
3
2
1
```

## Lists and Option

A list of titles has type `string[]`. When you start with an empty list,
specify its type. `std::append` returns a new list. Compare the length of
the original with the result.

<!-- ixion-example: lists -->
```ixion
use <std>

def main() {
    let empty: string[] = []
    let tasks = std::append(empty, "Buy bread")
    std::println(std::len(empty))
    std::println(tasks)
}
```

Output:

```text
0
[Buy bread]
```

### Looking up an element

Indices start at zero. A list of two items has positions `0` and `1`.
What happens if the program asks for position `2`?

<!-- ixion-example: option -->
```ixion
use <std>

def titleAt(tasks: string[], index: int): string {
    return case tasks[index] {
        Option::Some(title) => title,
        Option::None => "Empty",
    }
}

def main() {
    let tasks = ["Buy bread", "Water the plants"]
    std::println(titleAt(tasks, 0))
    std::println(titleAt(tasks, 2))
}
```

Output:

```text
Buy bread
Empty
```

The type of `tasks[index]` is `Option[string]`. A `Some` contains a title.
A `None` means the index is out of bounds. The `case` expression picks the
matching branch. Both branches produce a string that `titleAt` returns.

Strings have a different rule. `"abc"[0]` gives the string `"a"`, and an
out-of-bounds index causes a runtime error.

### Replacing an element

Use `std::updated` to replace an item. If the index exists, `Some` contains
the entire new list. The last line shows the original values.

<!-- ixion-example: updated -->
```ixion
use <std>

def main() {
    let before = [1, 2, 3]
    let result = std::updated(before, 1, 20)
    case result {
        Option::Some(after) => std::println(after),
        Option::None => std::println("Index out of bounds"),
    }
    std::println(before)
}
```

Output:

```text
[1, 20, 3]
[1, 2, 3]
```

Try changing the index from `1` to `3`. Which branch runs?

### The first item and the rest

You can also match the shape of the list directly. The pattern `[]` matches
only an empty list. In `[first, ..rest]`, `first` gets the first item and
`rest` gets a list of the remaining items.

<!-- ixion-example: patterns -->
```ixion
use <std>

def main() {
    let tasks = ["Buy bread", "Water the plants"]
    case tasks {
        [] => std::println("No tasks"),
        [first, ..rest] => {
            std::println(first)
            std::println(std::len(rest))
        },
    }
}
```

Output:

```text
Buy bread
1
```

## Modeling data

### Structs

A task has a title and a flag indicating whether it’s complete. Group them
in a `Task` struct. Pass the fields to the constructor in declaration order.

<!-- ixion-example: structs -->
```ixion
use <std>

type Task = struct { title: string, done: bool }

def main() {
    let task = Task("Buy bread", false)
    let finished = task with { done = true }
    std::println(task.done)
    std::println(finished.done)
    std::println(finished.title)
}
```

Output:

```text
false
true
Buy bread
```

`with` creates a copy. The copy has a different `done` flag and keeps the title.

### Tuples

To return two values from a function, put them in a tuple.
Use `case` to unpack the pair in the same order.

<!-- ixion-example: tuples -->
```ixion
use <std>

def progress(): (int, int) {
    return (1, 3)
}

def main() {
    case progress() {
        (done, total) => std::println(total - done),
    }
}
```

Output:

```text
2
```

### Variants and conditions in case

To distinguish regular and urgent tasks, define a `Priority` type.
Only urgent tasks need to store the number of hours left.

<!-- ixion-example: guards -->
```ixion
use <std>

type Priority = enum { Normal, Urgent(hours: int) }

def label(priority: Priority): string {
    return case priority {
        Priority::Urgent(hours) if hours <= 1 => "!",
        Priority::Urgent(_) => "Urgent",
        Priority::Normal => "Normal",
    }
}

def main() {
    std::println(label(Priority::Urgent(1)))
    std::println(label(Priority::Urgent(3)))
    std::println(label(Priority::Normal))
}
```

Output:

```text
!
Urgent
Normal
```

An `enum` lists all possible variants. `case` tries branches from top to bottom.
With three hours left, the first condition fails and the second branch runs.
The underscore `_` discards a value you don’t need.

Swap the first two branches. The compiler will point out that the hours
check is now unreachable. If you delete the second branch from the original
example, some urgent tasks will have no matching branch.

### Reporting errors with Result

Use `Result` when the caller needs to know why an operation failed.
For example, integer division can return a quotient or an error message.

<!-- ixion-example: result -->
```ixion
use <std>

def divide(left: int, right: int): Result[int, string] {
    if right == 0 {
        return Result::Err("Cannot divide by zero")
    }
    return Result::Ok(left / right)
}

def show(result: Result[int, string]): unit {
    case result {
        Result::Ok(value) => std::println(value),
        Result::Err(message) => std::println(message),
    }
}

def main() {
    show(divide(10, 2))
    show(divide(10, 0))
}
```

Output:

```text
5
Cannot divide by zero
```

In `Result[int, string]`, the first type belongs to `Ok` and the second to `Err`.
The `divide` function checks the divisor before dividing. The caller uses
`show` to display the result.

### Type parameters

The square brackets in `Option` and `Result` specify the types inside.
Use the same idea to write a function that takes the first element of any list.

<!-- ixion-example: generics -->
```ixion
use <std>

def first[T](values: T[]): Option[T] {
    return values[0]
}

def main() {
    std::println(first([10, 20]))
    std::println(first(["Anna"]))
    std::println(first[int]([]))
}
```

Output:

```text
Some(10)
Some(Anna)
None()
```

In the first call `T` is `int`. In the second it’s `string`.
The empty list has no elements to infer a type from, so the third call
specifies `int` explicitly. The program prints `None()`, but the spelling
in source code is `Option::None` without parentheses.

### Union types

If an ID can be a number or a string, join the two types with `|`.
Each branch of `case` gets a value of a known type.

<!-- ixion-example: unions -->
```ixion
use <std>

type Id = int | string

def display(id: Id): string {
    return case id {
        int n => "#" + n,
        string text => text,
    }
}

def main() {
    std::println(display(7))
    std::println(display("IX-7"))
}
```

Output:

```text
#7
IX-7
```

The type `any` accepts any value. A `case` on `any` needs a branch that handles
all remaining values, such as `_ => "?"`.

## Functions as values

A lambda is a function without a name. You can store it in a variable and
pass it to another function. Read `(int) => int` as “takes an integer and
returns an integer.”

<!-- ixion-example: lambdas -->
```ixion
use <std>

def twice(f: (int) => int, n: int): int {
    return f(f(n))
}

def main() {
    let increment: (int) => int = lambda (n) { return n + 1 }
    std::println(twice(increment, 3))
}
```

Output:

```text
5
```

The first call turns `3` into `4`. The second turns `4` into `5`.

### When a lambda captures a value

Try to predict the second line of output. The type `() => int` means
the function takes no arguments.

<!-- ixion-example: captures -->
```ixion
use <std>

def main() {
    let mut number = 1
    let read: () => int = lambda () { return number }
    number = 2
    std::println(number)
    std::println(read())
}
```

Output:

```text
2
1
```

The lambda captured `1` when it was created. The variable `number` changed
later, but `read()` still returns `1`.

### Processing a list

Double the numbers, keep results greater than four and add them up.

<!-- ixion-example: functional-lists -->
```ixion
use <std>

def main() {
    let source = [1, 2, 3, 4]
    let doubled = std::map(source, lambda (value) { return value * 2 })
    let selected = std::filter(doubled, lambda (value) { return value > 4 })
    let total = std::fold(selected, 0, lambda (sum, value) { return sum + value })
    std::println(source)
    std::println(doubled)
    std::println(selected)
    std::println(total)
}
```

Output:

```text
[1, 2, 3, 4]
[2, 4, 6, 8]
[6, 8]
14
```

`map` applies a function to each number. `filter` keeps only `6` and `8`.
`fold` starts at zero and calls the lambda twice, first with `0` and `6`,
then with `6` and `8`. On an empty list it returns the initial value.

## Working with modules

Move the price calculation into a separate file. Create a directory named
`domain` next to `hello.ix` and save the following code as `domain/pricing.ix`.

<!-- ixion-module: domain/pricing -->
```ixion
pub type Price = struct { amount: int }

pub def addTax(price: Price): Price {
    return price with { amount = price.amount + 2 }
}
```

`pub` makes the type and function available to other files. Replace the contents
of `hello.ix` with the following program and run it from the repository root.

<!-- ixion-example: modules -->
```ixion
use <std>
use <domain/pricing>

def main() {
    let price: pricing::Price = pricing::Price(10)
    let result = pricing::addTax(price)
    std::println(result.amount)
}
```

Output:

```text
12
```

Leave the `.ix` extension off the import path in `use <domain/pricing>`.
The last part of the path supplies the module name, so the function call
starts with `pricing::`.

### Prelude and standard library

Ixion defines `Option` and `Result` in [prelude.ix](../src/main/ixion/stdlib/prelude.ix).
The compiler makes both types available automatically. Import `use <option>`
and `use <result>` to access their helper functions.

Double a price from the list and use zero when the index is out of bounds.
Then try applying a discount to a price that failed to load.

<!-- ixion-example: prelude-modules -->
```ixion
use <std>
use <option>
use <result>

def main() {
    let prices = [12, 7]
    let doubled = option::map(prices[1], lambda (n) { return n * 2 })
    std::println(option::unwrapOr(doubled, 0))
    std::println(option::unwrapOr(prices[5], 0))

    let price: Result[int, string] = Result::Err("offline")
    let discounted = result::map(price, lambda (n) { return n - 1 })
    std::println(discounted)
}
```

Output:

```text
14
0
Err(offline)
```

The first call to `map` doubles seven. The lookup at `prices[5]` gives `None`,
so `unwrapOr` returns the fallback. The final call to `map` preserves the
`offline` error and skips the discount calculation.

| Goal | [option](../src/main/ixion/stdlib/option.ix) | [result](../src/main/ixion/stdlib/result.ix) |
| --- | --- | --- |
| Check the variant | `isSome`, `isNone` | `isOk`, `isErr` |
| Get the value or a fallback | `unwrapOr` | `unwrapOr` |
| Transform the value inside `Some` or `Ok` | `map` | `map` |
| Call a function that already returns an `Option` or `Result` | `flatMap` | `flatMap` |

For example, `option::flatMap(index, lambda (i) { return prices[i] })` takes
an index wrapped in `Option[int]` and returns `Option[int]`. Using `map`
here would give a nested `Option[Option[int]]`.

If your project root contains an `option.ix` file, `use <option>` loads that
file. Rename the local file to access the standard module.

### Built-in modules

Import `strings` the same way. To compare two strings regardless of case,
convert both to lowercase first.

<!-- ixion-example: strings -->
```ixion
use <std>

use <strings>

def main() {
    let a = strings::toLowerCase("Hello")
    let b = strings::toLowerCase("HELLO")
    std::println(strings::equals(a, b))
}
```

Output:

```text
true
```

Explore other modules in these programs.

| Goal | Example |
| --- | --- |
| Read settings from JSON | [json_config.ix](../examples/json_config.ix) |
| Send an HTTP request | [http.ix](../examples/http.ix) |
| Start an HTTP server | [server.ix](../examples/server.ix) |
| Wait for a background task | [async.ix](../examples/async.ix) |

## A task list

Put the pieces together. Each task has a title and a status.
Mark the first task as complete and print only the remaining tasks.

<!-- ixion-example: tasks-project -->
```ixion
use <std>

type Status = enum { Open, Done }
type Task = struct { title: string, status: Status }

def isOpen(task: Task): bool {
    return case task.status {
        Status::Open => true,
        Status::Done => false,
    }
}

def main() {
    let bread = Task("Buy bread", Status::Open)
    let plants = Task("Water the plants", Status::Open)
    let tasks = [bread with { status = Status::Done }, plants]
    let pending = std::filter(tasks, lambda (task) { return isOpen(task) })

    std::println(std::len(pending))
    for task : pending {
        std::println(task.title)
    }
}
```

Output:

```text
1
Water the plants
```

The list contains a copy of `bread` with status `Done`. After `filter`, only
`plants` remains in `pending`.

Try adding a `Paused` status. The compiler will show you where to decide
whether a paused task counts as open. Then change the program to print
“No tasks” when the list is empty.

## Troubleshooting

| What happened | What to check |
| --- | --- |
| Gradle won’t start | Check `JAVA_HOME` and the JDK version. For `permission denied` on macOS or Linux, run `chmod +x gradlew` |
| Module not found | Run the command from the repository root. Check the path and capitalization in `use` |
| Cannot change a variable | Use `let mut` for a counter, `with` for a struct field and `std::updated` for a list element |
| Cannot infer the type of an empty list | Supply a type, as in `let tasks: Task[] = []` |
| Expected `int`, got `Option[int]` | Handle the result of indexing with [`case`](#lists-and-option) |
| `match.non_exhaustive` | Check for missing cases, including `None` and `[]`. A guarded branch may fail its condition |
| `match.unreachable` | Move the broader pattern below the more specific one |
| A function can finish without returning a value | Check for `return` on every path. A function does not automatically return its last expression |
