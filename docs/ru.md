# Первые шаги в Ixion

[English](en.md) · [Спецификация](../spec/specification.ru.md) · [Примеры программ](../examples/)

Сначала выведем приветствие в терминал. Затем напишем программу, которая
хранит список задач и показывает, что осталось сделать.

[Запуск](#подготовка-и-запуск) · [Переменные](#переменные-и-условия) ·
[Функции](#функции-и-циклы) · [Списки](#списки-и-option) · [Типы данных](#как-описать-данные) ·
[Лямбды](#функции-как-значения) · [Модули](#модули-и-несколько-файлов) ·
[Проект](#список-задач) · [Ошибки](#частые-ошибки)

## Подготовка и запуск

Установите JDK 21 и [скачайте исходники Ixion](../README.md#build-from-source).
Откройте терминал в папке с `gradlew`. Проверьте, что `java -version` и
`javac -version` показывают версию 21.

Создайте рядом с `gradlew` файл `hello.ix`.

<!-- ixion-example: hello -->
```ixion
use <std>

def main() {
    std::println("Привет, Ixion!")
}
```

Вывод:

```text
Привет, Ixion!
```

На macOS и Linux запустите программу из терминала.

```sh
./gradlew -q -I docs/run-ixion.gradle runIxion --args="hello.ix"
```

В Windows используйте PowerShell.

```powershell
.\gradlew.bat -q -I docs/run-ixion.gradle runIxion --args="hello.ix"
```

Устанавливать Gradle отдельно не нужно. При первом запуске он скачает зависимости. [Скрипт запуска](run-ixion.gradle)
соберёт компилятор и запустит программу.

Ixion работает на JVM. Выполнение начинается с `main`. Строка `use <std>`
подключает стандартный модуль, а `std::println` печатает текст и переводит строку.

Дальше заменяйте содержимое `hello.ix` целиком и повторяйте команду.
Чтобы посмотреть сгенерированный код на Java, передайте
`--args="--java --compile-only hello.ix"` и откройте каталог `.out`.

## Переменные и условия

Представим, что у нас три задачи. Одну мы уже выполнили. Сколько осталось?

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

Вывод:

```text
2
```

`let` даёт значению имя. Здесь `total` остаётся равным трём.
Счётчик `done` меняется, поэтому для него нужен `let mut`.
Запись `done += 1` сокращает `done = done + 1`.

Компилятор определяет тип по значению. Можно указать его явно,
например `let total: int = 3`. Если присвоить счётчику строку, компилятор
сообщит об ошибке до запуска программы.

| Значение | Тип | Пример использования |
| --- | --- | --- |
| `3` | `int` | Количество задач |
| `1.5`, `1.5d` | `float`, `double` | Время в часах |
| `true`, `false` | `bool` | Задача выполнена или нет |
| `'A'` | `char` | Одна буква |
| `"Купить хлеб"` | `string` | Название задачи |

Теперь выведем сообщение в зависимости от числа выполненных задач.

<!-- ixion-example: conditions -->
```ixion
use <std>

def main() {
    let total = 3
    let done = 1
    if done == total {
        std::println("Готово")
    } else {
        std::println("В работе")
    }
}
```

Вывод:

```text
В работе
```

Измените `done` на `3`. Условие `done == total` станет истинным, и выполнится
первая ветвь. Для более сложных условий есть `&&` (и), `||` (или) и `!` (не).

## Функции и циклы

Вынесем подсчёт оставшихся задач в функцию. Теперь её можно вызвать для
двух разных списков.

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

Вывод:

```text
2
0
```

В объявлении функции после имени каждого параметра указывают его тип. После закрывающей скобки стоит тип результата.
`return` возвращает значение и завершает функцию. Если тип результата опущен,
как у `main`, функция возвращает `unit` и может просто дойти до конца.

Цикл `for` перебирает элементы по порядку. Выведем названия задач.

<!-- ixion-example: for -->
```ixion
use <std>

def main() {
    for title : ["Купить хлеб", "Полить цветы"] {
        std::println(title)
    }
}
```

Вывод:

```text
Купить хлеб
Полить цветы
```

Когда число повторений зависит от условия, подойдёт `while`.
Проверка идёт перед каждым шагом, поэтому ноль уже не выводится.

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

Вывод:

```text
3
2
1
```

## Списки и Option

Список названий имеет тип `string[]`. Если он пока пуст, укажите тип явно.
`std::append` возвращает новый список. Сравните длину исходного списка с результатом.

<!-- ixion-example: lists -->
```ixion
use <std>

def main() {
    let empty: string[] = []
    let tasks = std::append(empty, "Купить хлеб")
    std::println(std::len(empty))
    std::println(tasks)
}
```

Вывод:

```text
0
[Купить хлеб]
```

### Доступ по индексу

Индексы начинаются с нуля. В списке из двух элементов есть позиции `0` и `1`.
Что делать, если программа запросит позицию `2`?

<!-- ixion-example: option -->
```ixion
use <std>

def titleAt(tasks: string[], index: int): string {
    return case tasks[index] {
        Option::Some(title) => title,
        Option::None => "Пусто",
    }
}

def main() {
    let tasks = ["Купить хлеб", "Полить цветы"]
    std::println(titleAt(tasks, 0))
    std::println(titleAt(tasks, 2))
}
```

Вывод:

```text
Купить хлеб
Пусто
```

Тип `tasks[index]` — `Option[string]`. Внутри `Some` лежит название, а `None`
означает, что такого индекса нет. Выражение `case` выбирает подходящую ветвь.
Здесь обе ветви дают строку, которую возвращает `titleAt`.

У строк другое правило. `"abc"[0]` даёт строку `"a"`, а выход за пределы
строки приводит к ошибке при выполнении.

### Замена элемента

Для замены используйте `std::updated`. Если индекс существует, внутри `Some`
будет целый новый список. Последняя строка показывает исходные значения.

<!-- ixion-example: updated -->
```ixion
use <std>

def main() {
    let before = [1, 2, 3]
    let result = std::updated(before, 1, 20)
    case result {
        Option::Some(after) => std::println(after),
        Option::None => std::println("Индекс за границами"),
    }
    std::println(before)
}
```

Вывод:

```text
[1, 20, 3]
[1, 2, 3]
```

Попробуйте заменить индекс `1` на `3`. Какая ветвь выполнится?

### Первый элемент и остаток

Иногда удобнее сразу описать, как выглядит список. Образец `[]` подходит
только пустому списку. В `[first, ..rest]` имя `first` получает первый элемент,
а `rest` — список остальных.

<!-- ixion-example: patterns -->
```ixion
use <std>

def main() {
    let tasks = ["Купить хлеб", "Полить цветы"]
    case tasks {
        [] => std::println("Задач нет"),
        [first, ..rest] => {
            std::println(first)
            std::println(std::len(rest))
        },
    }
}
```

Вывод:

```text
Купить хлеб
1
```

## Как описать данные

### Структуры

У задачи есть название и признак выполнения. Объединим их в структуру
`Task`. Поля передаются конструктору в порядке объявления.

<!-- ixion-example: structs -->
```ixion
use <std>

type Task = struct { title: string, done: bool }

def main() {
    let task = Task("Купить хлеб", false)
    let finished = task with { done = true }
    std::println(task.done)
    std::println(finished.done)
    std::println(finished.title)
}
```

Вывод:

```text
false
true
Купить хлеб
```

`with` создаёт копию. У неё другое значение `done`, а название сохранилось.

### Кортежи

Чтобы вернуть два значения из функции, их можно собрать в кортеж.
Разберём пару через `case` в том же порядке.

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

Вывод:

```text
2
```

### Варианты и условия в case

Если важно различать обычные и срочные задачи, заведём тип `Priority`.
Только для срочных задач будем хранить число оставшихся часов.

<!-- ixion-example: guards -->
```ixion
use <std>

type Priority = enum { Normal, Urgent(hours: int) }

def label(priority: Priority): string {
    return case priority {
        Priority::Urgent(hours) if hours <= 1 => "!",
        Priority::Urgent(_) => "Срочно",
        Priority::Normal => "Обычно",
    }
}

def main() {
    std::println(label(Priority::Urgent(1)))
    std::println(label(Priority::Urgent(3)))
    std::println(label(Priority::Normal))
}
```

Вывод:

```text
!
Срочно
Обычно
```

`enum` перечисляет все варианты. `case` проверяет их сверху вниз.
Если до срока три часа, условие первой ветви ложно и срабатывает вторая.
Знак `_` пропускает ненужное значение.

Поменяйте первые две ветви местами. Компилятор заметит, что теперь до
проверки часов дело никогда не дойдёт. Если удалить вторую ветвь из исходного
примера, останутся срочные задачи, для которых ответа нет.

### Ошибки и Result

Если важно объяснить причину неудачи, используйте `Result`. Например, при
делении двух целых чисел можно вернуть частное или сообщение об ошибке.

<!-- ixion-example: result -->
```ixion
use <std>

def divide(left: int, right: int): Result[int, string] {
    if right == 0 {
        return Result::Err("Нельзя делить на ноль")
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

Вывод:

```text
5
Нельзя делить на ноль
```

В `Result[int, string]` первый тип относится к `Ok`, второй — к `Err`.
Функция `divide` проверяет делитель до деления, а `show` решает, что показать.

### Параметры типов

У `Option` и `Result` тип содержимого указывают в квадратных скобках.
Попробуем тот же приём для функции, которая берёт первый элемент любого списка.

<!-- ixion-example: generics -->
```ixion
use <std>

def first[T](values: T[]): Option[T] {
    return values[0]
}

def main() {
    std::println(first([10, 20]))
    std::println(first(["Аня"]))
    std::println(first[int]([]))
}
```

Вывод:

```text
Some(10)
Some(Аня)
None()
```

В первом вызове `T` означает `int`, во втором — `string`.
У пустого списка нет элементов, по которым можно определить тип, поэтому
в третьем вызове мы указали `int` сами. При выводе на экран вы увидите
`None()`. В коде этот вариант пишется без скобок — `Option::None`.

### Объединения типов

Если идентификатор может быть числом или строкой, запишите оба типа через `|`.
В каждой ветви `case` уже известен конкретный тип.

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

Вывод:

```text
#7
IX-7
```

`any` допускает вообще любое значение. Для него в конце `case` понадобится
ветвь на все оставшиеся случаи, например `_ => "?"`.

## Функции как значения

Лямбда — функция без имени. Её можно сохранить в переменной и передать
другой функции. Запись `(int) => int` читается «принимает целое, возвращает целое».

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

Вывод:

```text
5
```

Первый вызов превращает `3` в `4`, второй — `4` в `5`.

### Когда лямбда запоминает значение

Попробуйте предсказать вторую строку вывода. Запись `() => int` означает,
что у функции нет аргументов.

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

Вывод:

```text
2
1
```

Лямбда запомнила `1` при создании. Позже переменная `number` изменилась,
но `read()` по-прежнему возвращает `1`.

### Обработка списка

Удвоим числа, оставим результаты больше четырёх и найдём их сумму.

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

Вывод:

```text
[1, 2, 3, 4]
[2, 4, 6, 8]
[6, 8]
14
```

`map` применяет функцию к каждому числу. `filter` оставляет только `6` и `8`.
`fold` начинает с нуля и дважды вызывает лямбду — сначала с `0` и `6`,
затем с `6` и `8`. Если список пуст, результатом будет начальное значение.

## Модули и несколько файлов

Вынесем расчёт цены в отдельный файл. Создайте рядом с `hello.ix` папку
`domain`, а в ней файл `pricing.ix`.

<!-- ixion-module: domain/pricing -->
```ixion
pub type Price = struct { amount: int }

pub def addTax(price: Price): Price {
    return price with { amount = price.amount + 2 }
}
```

`pub` открывает тип и функцию для других файлов. Теперь замените содержимое
`hello.ix` и запустите его из корня репозитория.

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

Вывод:

```text
12
```

В `use <domain/pricing>` путь указывают без `.ix`. Последняя часть пути даёт
имя модуля, поэтому перед функцией пишем `pricing::`.

### Prelude и стандартная библиотека

`Option` и `Result` объявлены на Ixion в [prelude.ix](../src/main/ixion/stdlib/prelude.ix).
Компилятор подключает их автоматически. Чтобы использовать готовые функции
для этих типов, добавьте `use <option>` и `use <result>`.

Удвоим цену из списка. Если такой позиции нет, выведем ноль. Затем попробуем
применить скидку к цене, которую не удалось загрузить.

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

Вывод:

```text
14
0
Err(offline)
```

В первом случае `map` удваивает семёрку. Во втором `prices[5]` даёт `None`,
и `unwrapOr` возвращает запасное значение. В третьем `map` сохраняет ошибку
`offline` и пропускает расчёт скидки.

| Задача | [option](../src/main/ixion/stdlib/option.ix) | [result](../src/main/ixion/stdlib/result.ix) |
| --- | --- | --- |
| Проверить вариант | `isSome`, `isNone` | `isOk`, `isErr` |
| Получить значение или подставить запасное | `unwrapOr` | `unwrapOr` |
| Преобразовать значение внутри `Some` или `Ok` | `map` | `map` |
| Вызвать функцию, которая сама возвращает `Option` или `Result` | `flatMap` | `flatMap` |

Например, `option::flatMap(index, lambda (i) { return prices[i] })` берёт
индекс из `Option[int]` и возвращает `Option[int]`. С `map` здесь получился
бы вложенный `Option[Option[int]]`.

Если в корне проекта есть собственный `option.ix`, импорт `use <option>`
подключит его. Для доступа к стандартному модулю переименуйте локальный файл.

### Встроенные модули

Тем же способом подключается `strings`. Перед сравнением
приведём обе строки к нижнему регистру.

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

Вывод:

```text
true
```

Другие модули можно посмотреть в готовых программах.

| Задача | Пример |
| --- | --- |
| Прочитать настройки из JSON | [json_config.ix](../examples/json_config.ix) |
| Выполнить HTTP-запрос | [http.ix](../examples/http.ix) |
| Запустить HTTP-сервер | [server.ix](../examples/server.ix) |
| Дождаться завершения фоновой задачи | [async.ix](../examples/async.ix) |

## Список задач

Соберём программу из знакомых частей. У каждой задачи есть название и статус.
Отметим первую задачу выполненной и выведем только оставшиеся.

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
    let bread = Task("Купить хлеб", Status::Open)
    let plants = Task("Полить цветы", Status::Open)
    let tasks = [bread with { status = Status::Done }, plants]
    let pending = std::filter(tasks, lambda (task) { return isOpen(task) })

    std::println(std::len(pending))
    for task : pending {
        std::println(task.title)
    }
}
```

Вывод:

```text
1
Полить цветы
```

Список получает копию `bread` со статусом `Done`. После `filter` в `pending`
остаётся только `plants`.

Попробуйте добавить статус `Paused`. Компилятор покажет, где нужно решить,
считать ли отложенную задачу открытой. Затем измените программу так, чтобы
для пустого списка она печатала «Задач нет».

## Частые ошибки

| Что произошло | Что проверить |
| --- | --- |
| Gradle не запускается | Проверьте `JAVA_HOME` и версию JDK. На macOS и Linux при ошибке `permission denied` выполните `chmod +x gradlew` |
| Модуль не найден | Запускайте команду из корня репозитория. Проверьте путь и регистр букв в `use` |
| Нельзя изменить переменную | Для счётчика нужен `let mut`, для поля структуры — `with`, для элемента списка — `std::updated` |
| Неясен тип пустого списка | Укажите тип, например `let tasks: Task[] = []` |
| Ожидался `int`, получен `Option[int]` | Разберите результат индексации через [`case`](#списки-и-option) |
| `match.non_exhaustive` | Проверьте пропущенные варианты, включая `None` и `[]`. Ветвь с условием может не сработать |
| `match.unreachable` | Перенесите более общий образец ниже конкретного |
| Функция не всегда возвращает значение | Проверьте `return` во всех ветвях. Последнее выражение в теле функции само по себе не возвращается |
