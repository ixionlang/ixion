<div align="center">
  <img src="https://github.com/ixionlang/ixion/blob/main/assets/logo.png" width="500">

Multi-paradigm compiled programming language for the jvm platform.
</div>


Specification: [Русский](spec/specification.ru.md) ·
[English](spec/specification.en.md)

Docs: [Русский](docs/ru.md) · [English](docs/en.md)


### Build from source

Install JDK 21 and make sure `java -version` reports version 21. The repository includes the Gradle Wrapper, which downloads Gradle and the project dependencies on the first build.

Clone the repository and open its root directory.

```sh
git clone https://github.com/ixionlang/ixion.git
cd ixion
```

On macOS or Linux, run:

```sh
./gradlew build
```

On Windows, run this in PowerShell:

```powershell
.\gradlew.bat build
```

The build runs the tests and writes the compiler JAR to `build/libs/`.

### Standard library

[prelude.ix](src/main/ixion/stdlib/prelude.ix) declares `Option` and `Result`.
Both types are available in every module. Import [option](src/main/ixion/stdlib/option.ix)
or [result](src/main/ixion/stdlib/result.ix) for their [helper functions](docs/en.md#prelude-and-standard-library).

To add a library module, put an `.ix` file under [stdlib](src/main/ixion/stdlib/),
mark its public declarations with `pub` and rebuild. The import path is relative
to that directory, without the extension. Gradle packages the sources in the
compiler JAR. The compiler loads each imported module once per compilation.
Library modules can import other bundled modules without picking up project files.
The compiler reserves the top-level `$stdlib` package for generated library classes.

When embedding the compiler, use `IxFile.sourceFile` to read the path and text of
any module. The original `IxFile.file` getter returns a `java.io.File` for disk
sources only. Check `isLibrary` before calling it on imported modules.

### Tests

Run `./gradlew test` with JDK 21. The [Kotlin tests](src/test/kotlin/) compile
and run [Ixion test programs](src/test/ixion/) and check diagnostics for invalid
programs. Gradle makes `src/test/ixion` available on the test classpath only.
The [test library](src/test/ixion/stdlib/) exercises imports without shipping
test modules in the compiler JAR.

### Examples

tree: 
```scala
use <std>

type Tree[T] = enum {
  Leaf(value: T),
  Node(left: Tree[T], right: Tree[T]),
}

def mapTree[A, B](tree: Tree[A], f: (A) => B): Tree[B] {
  return case tree {
    Tree::Leaf(value) => Tree::Leaf(f(value)),
    Tree::Node(left, right) => Tree::Node(mapTree(left, f), mapTree(right, f)),
  }
}

def main() {
  let tree = Tree::Node(Tree::Leaf(-1), Tree::Leaf(7))
  std::println(mapTree(tree, lambda (n) { return n > 0 }))
}
```


Result:

```scala
use <std>

def mapResult[A, B, E](result: Result[A, E], f: (A) => B): Result[B, E] {
    return case result {
        Result::Ok(value) => Result::Ok(f(value)),
        Result::Err(error) => Result::Err(error),
    }
}

def main() {
    let success: Result[int, string] = Result::Ok(21)
    let failure: Result[int, string] = Result::Err("offline")

    std::println(mapResult(success, lambda (n) { return n >= 18 }))
    // Ok(true)

    std::println(mapResult(failure, lambda (n) { return n >= 18 }))
    // Err(offline)
}

```


### Contributions
We will review and help with all reasonable pull requests as long as the guidelines below are met.

- The license header must be applied to all java source code files.
- IDE or system-related files should be added to the .gitignore, never committed in pull requests.
- In general, check existing code to make sure your code matches relatively close to the code already in the project.
- Favour readability over compactness.
- If you need help, check out the [Google Java Style Guide](https://google.github.io/styleguide/javaguide.html) for a reference.
