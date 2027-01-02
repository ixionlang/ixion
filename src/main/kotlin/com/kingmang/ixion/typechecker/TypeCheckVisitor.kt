package com.kingmang.ixion.typechecker

import com.kingmang.ixion.Visitor
import com.kingmang.ixion.api.Context
import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.api.IxFile
import com.kingmang.ixion.api.SourceFile
import com.kingmang.ixion.ast.*
import com.kingmang.ixion.codegen.foundClass
import com.kingmang.ixion.exception.*
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.matching.*
import com.kingmang.ixion.parser.Node
import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.typechecker.TypeResolver.typesMatch
import com.kingmang.ixion.types.ExternalType
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.TupleType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter
import com.kingmang.ixion.types.UnionType
import com.kingmang.ixion.types.UnresolvedType
import java.util.*

/**
 * Visitor for type checking and validation of AST nodes
 * Ensures type safety and resolves type information throughout the program
 */
class TypeCheckVisitor @JvmOverloads constructor(
    private val ixApi: IxApi,
    rootContext: Context,
    ixFile: IxFile,
    private val prelude: PreludeBindings = PreludeTypes.defaults
) : Visitor<Optional<Type>> {
    /** Source snapshot used to report errors in this module. */
    private val file: SourceFile = ixFile.sourceFile

    /** Enclosing functions used to validate return expressions. */
    private val functionStack = Stack<DefType>()

    /** Return types collected separately for each lambda awaiting inference. */
    private val inferredLambdaReturns = IdentityHashMap<DefType, MutableList<Type>>()

    /** Scope supplying the visible bindings at the current node. */
    private var currentContext = rootContext

    /** Contextual type supplied by the enclosing expression or declaration. */
    private var expectedType: Type? = null

    /** Stops the current check after a diagnostic has been recorded. */
    private class CheckFailure : RuntimeException(null, null, false, false)

    /** Reports a diagnostic at [node] and aborts the current check. */
    private fun fail(node: Node, message: String): Nothing {
        FeatureException().send(ixApi, file, node, message)
        throw CheckFailure()
    }

    /** Checks an expression under a temporary expected type and restores the previous context. */
    private fun check(expression: Expression, expected: Type? = null): Type {
        if (expression is AssignExpression) {
            fail(
                expression,
                "assignment.expression: assignment is a statement and has no result"
            )
        }
        val previous = expectedType
        expectedType = expected
        return try {
            expression.accept(this).orElseGet {
                UnresolvedType()
            }
        } catch (_: CheckFailure) {
            UnresolvedType()
        } finally {
            expectedType = previous
        }
    }

    /** Resolves type syntax against the current lexical scope. */
    private fun resolve(node: TypeStatement): Type = TypeSyntax.resolve(
        node,
        { name, syntax ->
            currentContext.getType(name) ?: fail(syntax, "type.unknown: $name")
        },
        { message ->
            fail(node, "type.invalid: $message")
        })

    /** Records the checked type on the expression and returns it to the visitor caller. */
    private fun result(expression: Expression, type: Type): Optional<Type> {
        expression.realType = type
        return Optional.of(type)
    }

    /** Applies inferred arguments to a declaration's scoped type parameters. */
    private fun substitute(type: Type, parameters: List<TypeParameter>, arguments: Map<String, Type>): Type =
        TypeSubstitution.apply(type, parameters.associateWith {
            arguments[it.name] ?: it
        })

    /** Matches formal and actual type structure to infer generic arguments. */
    private fun infer(
        template: Type,
        actual: Type,
        parameters: List<TypeParameter>,
        arguments: MutableMap<String, Type>,
        fixed: Set<String> = emptySet()
    ) {
        fun inferAll(formal: List<Type>, supplied: List<Type>) {
            if (formal.size != supplied.size) return
            for (index in formal.indices) {
                infer(formal[index], supplied[index], parameters, arguments, fixed)
            }
        }

        when {
            template is TypeParameter && template in parameters -> {
                val old = arguments[template.name]
                if (old == null) {
                    arguments[template.name] = actual
                } else if (template.name !in fixed && old.identity != actual.identity) {
                    arguments[template.name] =
                        common(listOf(old, actual))
                }
            }

            template is AdtType && actual is AdtType && template.declaration.id == actual.declaration.id ->
                inferAll(template.arguments, actual.arguments)

            template is AppliedStructType && actual is AppliedStructType && template.declarationId == actual.declarationId ->
                inferAll(template.arguments, actual.arguments)

            template is ListType && actual is ListType -> infer(
                template.element,
                actual.element,
                parameters,
                arguments,
                fixed
            )

            template is TupleType && actual is TupleType -> inferAll(template.elements, actual.elements)

            template is LambdaType && actual is LambdaType -> {
                if (template.parameters.size != actual.parameters.size) return
                inferAll(template.parameters.map { it.second }, actual.parameters.map { it.second })
                infer(template.returnType, actual.returnType, parameters, arguments, fixed)
            }
        }
    }

    /** Checks for occurrences of the supplied type parameters within a type. */
    private fun containsParameter(type: Type, parameters: List<TypeParameter>): Boolean = when (type) {
        is TypeParameter -> type in parameters
        is AdtType -> type.arguments.any {
            containsParameter(it, parameters)
        }
        is AppliedStructType -> type.arguments.any {
            containsParameter(it, parameters)
        }
        is ListType -> containsParameter(type.element, parameters)
        is TupleType -> type.elements.any {
            containsParameter(it, parameters)
        }
        is LambdaType -> type.parameters.any {
            containsParameter(
                it.second,
                parameters
            )
        } || containsParameter(type.returnType, parameters)

        is UnionType -> type.alternatives.any {
            containsParameter(it, parameters)
        }
        else -> false
    }

    /** Identifies expressions whose inference depends on an expected type. */
    private fun contextual(expression: Expression): Boolean = when (expression) {
        is LiteralListExpression -> expression.entries.isEmpty()
        is LambdaExpression -> expression.parameters.any {
            it.type == null
        }
        is IdentifierExpression -> (currentContext.getVariable(expression.identifier.source) as? ConstructorType)?.variant?.fields?.isEmpty() == true
        else -> false
    }

    /** Combines result types while retaining resolved declaration information. */
    private fun common(types: List<Type>): Type {
        val values = types.filter {
            it !== PrimitiveType.NEVER
        }.distinctBy {
            it.identity
        }
        if (values.isEmpty()) {
            return PrimitiveType.NEVER
        }
        if (values.size == 1) {
            return values.single()
        }
        val builtInTypes = values.filterIsInstance<PrimitiveType>()
        if (builtInTypes.size == values.size && builtInTypes.all(PrimitiveType::isNumeric)) {
            return builtInTypes.reduce { left, right ->
                BinaryRules.promote(left, right)
            }
        }
        return UnionType.of(values)
    }

    /** Records the unit type. */
    override fun visitUnit(expression: UnitExpression): Optional<Type> = result(expression, PrimitiveType.UNIT)

    /** Checks components against the expected tuple positions. */
    override fun visitTuple(expression: TupleExpression): Optional<Type> {
        val expected = expectedType as? TupleType
        return result(
            expression,
            TupleType(expression.elements.mapIndexed { i, item ->
                check(item, expected?.elements?.getOrNull(i))
            })
        )
    }

    /** Resolves a reference with explicit type arguments. */
    private fun appliedReference(expression: TypeApplicationExpression): Type {
        val variable = currentContext.getVariable(expression.name.source)
        val overloads = currentContext.getFunctions(expression.name.source)
        val base = variable ?: overloads.singleOrNull() ?: if (overloads.isNotEmpty()) {
            val arity = expression.types.size
            val matching = overloads.filter {
                it.generics.size == arity
            }
            if (matching.size == 1) {
                matching.single()
            } else {
                fail(
                    expression,
                    if (matching.isEmpty()) "type.no_overload: ${expression.name.source}"
                    else "type.ambiguous_overload: ${expression.name.source}"
                )
            }
        } else fail(
            expression,
            "name.unknown: ${expression.name.source}"
        )
        val args = expression.types.map(::resolve)
        return when (base) {
            is ConstructorType -> {
                if (base.owner.parameters.size != args.size) {
                    fail(expression, "type.arity: ${base.name}")
                }
                ConstructorType(base.owner, base.variant, args)
            }

            is DefType -> {
                if (base.generics.size != args.size) {
                    fail(expression, "type.arity: ${base.name}")
                }
                expression.resolvedTypes = args
                base
            }

            is StructType -> {
                if (base.generics.size != args.size) {
                    fail(expression, "type.arity: ${base.name}")
                }
                AppliedStructType(base, args)
            }

            else -> fail(expression, "type.not_generic: ${expression.name.source}")
        }
    }

    /** Resolves explicit arguments and checks whether a variant still needs a payload. */
    override fun visitTypeApplication(expression: TypeApplicationExpression): Optional<Type> {
        val type = appliedReference(expression)
        return if (type is ConstructorType) {
            if (type.variant.fields.isNotEmpty()) {
                fail(expression, "constructor.requires_arguments: ${type.name}")
            }
            result(expression, construct(expression, type, emptyList()))
        } else result(expression, type)
    }

    /** Checks variant arguments and determines the applied algebraic result type. */
    private fun construct(node: Expression, constructor: ConstructorType, args: List<Expression>): AdtType {
        if (args.size != constructor.variant.fields.size) {
            fail(
                node,
                "constructor.arity: ${constructor.name} expects ${constructor.variant.fields.size} fields"
            )
        }
        val parameters = constructor.owner.parameters
        val arguments = linkedMapOf<String, Type>()
        constructor.arguments?.let {
            parameters.zip(it).forEach { (p, t) ->
                arguments[p.name] = t
            }
        }
        val expected = expectedType as? AdtType
        if (expected != null && expected.declaration.id == constructor.owner.id) {
            parameters.zip(expected.arguments).forEach { (p, t) ->
                arguments.putIfAbsent(p.name, t)
            }
        }
        val fixed = arguments.keys.toSet()
        for (i in args.indices.sortedBy {
            if (contextual(args[it])) {
                1
            } else {
                0
            }
        }) {
            val template = constructor.variant.fields[i].second
            val anticipated = substitute(template, parameters, arguments)
            val actual = check(args[i], anticipated.takeUnless {
                containsParameter(it, parameters)
            })
            infer(template, actual, parameters, arguments, fixed)
        }
        if (parameters.any {
            arguments[it.name] == null || arguments[it.name] is UnresolvedType || containsParameter(
                arguments.getValue(it.name),
                parameters
            )
        }) {
            fail(node, "type.cannot_infer: ${constructor.name}; provide type arguments or an expected type")
        }
        val type = constructor.owner.applied(parameters.map {
            arguments.getValue(it.name)
        })
        for ((i, field) in type.fields(constructor.variant).withIndex()) {
            val actual = check(args[i], field.second)
            if (!typesMatch(field.second, actual)) {
                fail(
                    args[i],
                    "constructor.field_type: expected ${field.second}, got $actual"
                )
            }
        }
        return type
    }

    /** Checks replacement names and types against the base structure. */
    override fun visitUpdate(expression: UpdateExpression): Optional<Type> {
        val type = check(expression.base) as? StructType ?: fail(expression, "update.expected_struct")
        val names = hashSetOf<String>()
        for ((name, value) in expression.fields) {
            if (!names.add(name.source)) {
                fail(expression, "update.duplicate_field: ${name.source}")
            }
            val field = type.parameters.find {
                it.first == name.source
            } ?: fail(
                expression,
                "update.unknown_field: ${name.source}"
            )
            if (!typesMatch(field.second, check(value, field.second))) {
                fail(value, "update.field_type: ${name.source}")
            }
        }
        return result(expression, type)
    }

    /** Determines the block result in its local context. */
    override fun visitBlockExpression(expression: BlockExpression): Optional<Type> {
        val previous = currentContext
        currentContext = expression.block.context
        try {
            expression.block.accept(this)
            val type = if (ControlFlow.exits(expression.block)) PrimitiveType.NEVER else expression.result?.let {
                check(
                    it,
                    expectedType
                )
            } ?: PrimitiveType.UNIT
            return result(expression, type)
        } finally {
            currentContext = previous
        }
    }

    /** Checks patterns, guards and coverage and combines the branch result types. */
    override fun visitCaseExpression(expression: CaseExpression): Optional<Type> {
        val expected = expectedType
        val subject = check(expression.subject)
        val rows = arrayListOf<List<CoverPattern>>()
        val results = arrayListOf<Type>()
        val previous = currentContext
        if (expression.branches.isEmpty() && subject !== PrimitiveType.NEVER) {
            fail(
                expression,
                "match.empty: only never permits an empty case"
            )
        }
        try {
            for (branch in expression.branches) {
                currentContext = previous
                val plan = PatternChecker(::resolve, {
                    previous.getType(it)
                }) { p, message ->
                    fail(
                        p,
                        message
                    )
                }.check(branch.pattern, subject)
                branch.plan = plan
                val witness = PatternCoverage().witness(rows, listOf(plan.coverage), listOf(subject))
                if (witness == null) {
                    fail(
                        branch.pattern,
                        "match.unreachable: branch is covered by preceding unguarded patterns"
                    )
                }
                for (binding in plan.bindings) {
                    branch.context.setVariableType(binding.name, binding.type)
                }
                currentContext = branch.context
                if (branch.guard != null && check(branch.guard) !== PrimitiveType.BOOLEAN) {
                    fail(
                        branch.guard,
                        "match.guard_type: expected bool"
                    )
                }
                val type = check(branch.body, expected)
                if (expected != null && type !is UnresolvedType && !typesMatch(expected, type)) {
                    fail(
                        branch.body,
                        "match.branch_type: expected $expected, got $type"
                    )
                }
                results.add(type)
                if (branch.guard == null) {
                    rows.add(listOf(plan.coverage))
                }
            }
            val missing = PatternCoverage().witness(rows, listOf(CoverPattern()), listOf(subject))
            if (missing != null) {
                fail(expression, "match.non_exhaustive: missing ${missing.single()}")
            }
        } catch (limit: IllegalStateException) {
            fail(expression, limit.message ?: "match.analysis_limit")
        } finally {
            currentContext = previous
        }
        return result(
            expression, if (expected != null && results.any {
                it !== PrimitiveType.NEVER
            }) {
                expected
            } else common(results)
        )
    }

    /** Checks one statement and recovers from a reported failure. */
    override fun visit(statement: Statement): Optional<Type> {
        return try {
            statement.accept(this)
        } catch (_: CheckFailure) {
            Optional.empty()
        }
    }

    /** Skips aliases resolved during declaration collection. */
    override fun visitTypeAlias(statement: TypeAliasStatement): Optional<Type> {
        // Aliases are fully resolved before any body is checked.
        return Optional.empty()
    }

    /** Checks that the assigned value fits the target type. */
    override fun visitAssignExpr(expression: AssignExpression): Optional<Type> {
        val target = expression.left
        when (target) {
            is PropertyAccessExpression -> fail(target, "mutation.field: use a functional update with with")
            is IndexAccessExpression -> fail(target, "mutation.index: use std::updated and handle Option")
            !is IdentifierExpression -> fail(target, "mutation.target: expected a mutable local binding")
        }
        val name = target.identifier.source
        if (currentContext.getVariableMutability(name) == com.kingmang.ixion.api.IxionConstant.Mutability.IMMUTABLE) {
            fail(target, "mutation.immutable_binding: $name")
        }
        checkInitializer(expression, name, expression.right, check(target))
        return Optional.empty()
    }

    /** Checks a binding's initializer against its optional annotation. */
    private fun checkInitializer(node: Node, name: String, value: Expression, expected: Type?): Type {
        val actual = check(value, expected)
        if (expected == null) return actual
        if (!typesMatch(expected, actual)) {
            BadAssignmentException().send(ixApi, file, node, name, expected.name, actual.name)
        }
        return expected
    }

    /** Returns no type for a malformed expression. */
    override fun visitBad(expression: BadExpression): Optional<Type> {
        return Optional.empty()
    }

    /** Determines the operator result from both operand types. */
    override fun visitBinaryExpr(expression: BinaryExpression): Optional<Type> {
        val left = check(expression.left)
        val right = check(expression.right)
        val operator = expression.operator
        if (left is PrimitiveType && right is PrimitiveType) {
            val type = BinaryRules.result(operator.type, left, right)
            if (type != null) return result(expression, type)
        } else if (operator.type == TokenType.EQUAL || operator.type == TokenType.NOTEQUAL) {
            fail(expression, "operator.data_comparison: structural equality is not implemented yet")
        }
        CannotApplyOperatorException().send(ixApi, file, expression, operator.source, left.name, right.name)
        return Optional.empty()
    }

    /** Checks statements in their lexical scope. */
    override fun visitBlockStmt(statement: BlockStatement): Optional<Type> {
        val previous = currentContext
        currentContext = statement.context
        try {
            for (stmt in statement.statements.filterNotNull()) {
                try {
                    stmt.accept(this)
                } catch (_: CheckFailure) {
                }
            }
        } finally {
            currentContext = previous
        }
        return Optional.empty()
    }

    /**
     * @param expression Function call expression to type check
     * @return Optional containing the return type of the function call
     */
    private fun matchesOverload(candidate: DefType, arguments: List<Type>): Boolean {
        if (candidate.parameters.size != arguments.size) return false
        val generic = candidate.generics.mapIndexed { index, name ->
            TypeParameter(candidate.declarationId, index, name)
        }
        val inferred = linkedMapOf<String, Type>()
        for ((index, type) in arguments.withIndex()) {
            if (type !is UnresolvedType) infer(candidate.parameters[index].second, type, generic, inferred)
        }
        return arguments.indices.all { index ->
            val formal = candidate.parameters[index].second
            arguments[index] is UnresolvedType || typesMatch(substitute(formal, generic, inferred), arguments[index])
        }
    }

    /** Selects the callable declaration for a named invocation using the visible signatures. */
    private fun resolveCall(call: CallExpression, item: IdentifierExpression): Type {
        val name = item.identifier.source
        currentContext.getVariable(name)?.let { return it }
        val candidates = currentContext.getFunctions(name)
        if (candidates.isEmpty()) fail(item, "name.unknown: $name")
        candidates.singleOrNull()?.let { return it }

        // A lambda needs the parameter types of the selected overload.
        val types = call.arguments.map { if (it is LambdaExpression) UnresolvedType() else check(it) }
        val viable = candidates.filter { matchesOverload(it, types) }
        if (viable.isEmpty()) fail(call, "call.no_overload: $name")
        return viable.singleOrNull() ?: fail(call, "call.ambiguous_overload: $name")
    }

    /** Resolves the callee, checks arguments and specializes the result. */
    override fun visitCall(expression: CallExpression): Optional<Type> {
        var callee = when (val item = expression.item) {
            is IdentifierExpression -> resolveCall(expression, item)
            is TypeApplicationExpression -> appliedReference(item)
            else -> check(item)
        }
        // The native ABI takes Object, but only lists and the string overload are
        // language-level inputs. Explicit len[T] always selects the list signature.
        if (callee is DefType && callee.owner == "com/kingmang/ixion/modules/Prelude" &&
            callee.name == "len" && expression.item !is TypeApplicationExpression && expression.arguments.size == 1 &&
            check(expression.arguments.single()) === PrimitiveType.STRING
        ) {
            val original = callee
            callee = DefType(
                "len",
                arrayListOf("text" to PrimitiveType.STRING),
                declarationId = original.declarationId,
                native = original.native
            ).also { it.returnType = PrimitiveType.INT }
        }
        expression.item.realType = callee
        if (callee is ConstructorType) {
            return result(expression, construct(expression, callee, expression.arguments))
        }
        if (callee is DefType && callee.owner == "com/kingmang/ixion/modules/Prelude" && callee.name in setOf(
                "push",
                "pop"
            )
        ) {
            fail(expression, "list.immutable: use std::append or pattern matching instead of ${callee.name}")
        }
        val parameters: List<Pair<String, Type>>
        val returnType: Type
        val generic: List<TypeParameter>
        when (callee) {
            is DefType -> {
                parameters = callee.parameters
                returnType = callee.returnType
                generic = callee.generics.mapIndexed { i, name ->
                    TypeParameter(callee.declarationId, i, name)
                }
            }

            is StructType -> {
                parameters = callee.parameters
                returnType = callee
                generic = callee.generics.mapIndexed { i, name ->
                    TypeParameter(callee.declarationId, i, name)
                }
            }

            is LambdaType -> {
                parameters = callee.parameters
                returnType = callee.returnType
                generic = emptyList()
            }

            else -> fail(expression, "call.not_callable: ${callee.name}")
        }
        if (parameters.size != expression.arguments.size) {
            fail(
                expression,
                "call.arity: expected ${parameters.size} arguments"
            )
        }
        val arguments = linkedMapOf<String, Type>()
        (expression.item as? TypeApplicationExpression)?.resolvedTypes?.let {
            generic.zip(it).forEach { (p, t) ->
                arguments[p.name] = t
            }
        }
        expectedType?.takeIf {
            it != PrimitiveType.ANY && !(it is ExternalType && it.qualifiedName == "java.lang.Object")
        }
            ?.let {
                infer(returnType, it, generic, arguments)
            }
        val fixed = arguments.keys.toSet()
        for (i in parameters.indices.sortedBy {
            if (contextual(expression.arguments[it])) {
                1
            } else {
                0
            }
        }) {
            val anticipated = substitute(parameters[i].second, generic, arguments)
            val argument = expression.arguments[i]
            val expectation = if (argument is LambdaExpression && anticipated is LambdaType &&
                anticipated.parameters.none {
                    containsParameter(it.second, generic)
                }
            ) {
                if (containsParameter(anticipated.returnType, generic)) {
                    anticipated.copy(returnType = UnresolvedType("<lambda-result>"))
                } else {
                    anticipated
                }
            } else anticipated.takeUnless {
                containsParameter(it, generic)
            }
            val type = check(argument, expectation)
            infer(parameters[i].second, type, generic, arguments, fixed)
        }
        if (generic.any {
            arguments[it.name] == null || arguments[it.name] is UnresolvedType
        }) {
            fail(
                expression,
                "type.cannot_infer: ${callee.name}"
            )
        }
        expression.specialization = arguments.toMap()
        for (i in parameters.indices) {
            val expected = substitute(parameters[i].second, generic, arguments)
            val actual = check(expression.arguments[i], expected)
            if (!typesMatch(expected, actual)) {
                fail(
                    expression.arguments[i],
                    "call.argument_type: expected $expected, got $actual"
                )
            }
        }
        val resolved = if (callee is StructType && generic.isNotEmpty())
            AppliedStructType(callee, generic.map {
                arguments.getValue(it.name)
            }) else substitute(
            returnType,
            generic,
            arguments
        )
        return result(expression, resolved)
    }

    /** Returns no type for an omitted expression. */
    override fun visitEmpty(expression: EmptyExpression): Optional<Type> {
        return Optional.empty()
    }

    /** Returns the list type established during name analysis. */
    override fun visitEmptyList(expression: EmptyListExpression): Optional<Type> {
        return Optional.of(expression.realType)
    }

    /** Skips previously resolved enum declarations. */
    override fun visitEnum(statement: EnumStatement): Optional<Type> {
        return Optional.empty()
    }

    /** Checks the enclosed declaration. */
    override fun visitExport(statement: ExportStatement): Optional<Type> {
        statement.stmt.accept(this)
        return Optional.empty()
    }

    /** Checks the expression in statement position. */
    override fun visitExpressionStmt(statement: ExpressionStatement): Optional<Type> {
        if (statement.expression is AssignExpression) {
            statement.expression.accept(this)
        } else {
            check(statement.expression)
        }
        return Optional.of(statement.expression.realType)
    }

    /** Checks iterability and assigns the element type to the loop binding. */
    override fun visitFor(statement: ForStatement): Optional<Type> {
        val iterable = check(statement.expression)
        val element = when (iterable) {
            PrimitiveType.STRING -> PrimitiveType.CHAR
            is ListType -> iterable.element
            is ExternalType -> PrimitiveType.INT.takeIf { iterable.foundClass == Iterator::class.java }
            else -> null
        }
        if (element == null) {
            NotIterableException().send(ixApi, file, statement.expression, iterable.name)
        } else {
            statement.block.context.setVariableType(statement.name.source, element)
        }
        return statement.block.accept(this)
    }

    /** Checks the function body against its declared signature. */
    override fun visitFunctionStmt(statement: DefStatement): Optional<Type> {
        val function = statement.functionType ?: return Optional.empty()
        val body = requireNotNull(statement.body)
        functionStack.push(function)
        try {
            body.accept(this)
        } finally {
            functionStack.pop()
        }
        if (!ControlFlow.exits(body)) {
            if (function.returnType.identity != PrimitiveType.UNIT) {
                ReturnTypeMismatchException().send(
                    ixApi, file, statement, function.name, function.returnType.name, "unit"
                )
            }
            body.statements.add(ReturnStatement(Position(0, 0), EmptyExpression(Position(0, 0))))
        }
        return Optional.empty()
    }

    /** Propagates the enclosed expression's type. */
    override fun visitGroupingExpr(expression: GroupingExpression): Optional<Type> {
        return result(expression, check(expression.expression, expectedType))
    }

    /** Resolves a name in its expected type context. */
    override fun visitIdentifierExpr(expression: IdentifierExpression): Optional<Type> {
        val variable = currentContext.getVariable(expression.identifier.source)
        val functions = currentContext.getFunctions(expression.identifier.source)
        val type = variable ?: functions.singleOrNull() ?: fail(
            expression,
            if (functions.isEmpty()) "name.unknown: ${expression.identifier.source}"
            else "call.ambiguous_overload: ${expression.identifier.source}"
        )
        return if (type is ConstructorType) {
            if (type.variant.fields.isNotEmpty()) {
                fail(expression, "constructor.requires_arguments: ${type.name}")
            }
            result(expression, construct(expression, type, emptyList()))
        } else result(expression, type)
    }

    /** Checks the condition and both reachable branch bodies. */
    override fun visitIf(statement: IfStatement): Optional<Type> {
        if (check(statement.condition) !== PrimitiveType.BOOLEAN) {
            fail(statement.condition, "condition.expected_bool")
        }
        statement.trueBlock.accept(this)
        statement.falseStatement?.accept(this)
        return Optional.empty()
    }

    /** Skips imports already bound to the module. */
    override fun visitUse(statement: UseStatement): Optional<Type> {
        return Optional.empty()
    }

    /** Checks the receiver and requires an integer index. */
    override fun visitIndexAccess(expression: IndexAccessExpression): Optional<Type> {
        val expectedOption = (expectedType as? AdtType)?.takeIf {
            it.declaration.id == prelude.option.id
        }
        val source = check(expression.left, expectedOption?.arguments?.single()?.let(::ListType))
        val index = check(expression.right, PrimitiveType.INT)
        if (index != PrimitiveType.INT) {
            ParameterTypeMismatchException().send(ixApi, file, expression.right, index.name, "int")
        }
        val elementType = when (source) {
            PrimitiveType.STRING -> PrimitiveType.STRING
            is ListType -> prelude.optionOf(source.element)
            else -> {
                CannotApplyOperatorException().send(ixApi, file, expression, "[]", source.name, index.name)
                return Optional.empty()
            }
        }
        return result(expression, elementType)
    }

    /** Determines the literal's primitive type. */
    override fun visitLiteralExpr(expression: LiteralExpression): Optional<Type> {
        return result(expression, Literals.typeOf(expression.literal.type))
    }

    /** Checks element compatibility and determines the list type. */
    override fun visitLiteralList(expression: LiteralListExpression): Optional<Type> {
        val expected = expectedType as? ListType
        if (expression.entries.isEmpty() && expected == null) {
            fail(
                expression,
                "type.empty_list: provide an element type"
            )
        }
        val elements = expression.entries.map {
            check(it, expected?.element)
        }
        val content = expected?.element ?: common(elements)
        for ((index, type) in elements.withIndex()) {
            if (!typesMatch(content, type)) {
                fail(
                    expression.entries[index],
                    "list.element_type"
                )
            }
        }
        return result(expression, ListType(content))
    }

    /**
     * @param statement Match statement to type check
     * @return Empty optional as match statements don't produce values
     */

    override fun visitModuleAccess(expression: ModuleAccessExpression): Optional<Type> {
        expression.foreign.accept(this)
        return Optional.empty()
    }

    /** Uses the signature established by the enclosing declaration. */
    override fun visitParameterStmt(statement: ParameterStatement): Optional<Type> {
        return Optional.empty()
    }

    /** Checks the updated operand and records its type. */
    override fun visitPostfixExpr(expression: PostfixExpression): Optional<Type> {
        expression.realType = check(expression.expression)
        val target = expression.expression as? IdentifierExpression
        if (target != null && currentContext.getVariableMutability(target.identifier.source) == com.kingmang.ixion.api.IxionConstant.Mutability.IMMUTABLE) {
            fail(expression, "mutation.immutable_binding: ${target.identifier.source}")
        }

        if (expression.expression !is IdentifierExpression ||
            !(expression.realType is PrimitiveType && expression.realType.isNumeric)
        ) {
            CannotPostfixException().send(
                ixApi,
                file,
                expression.expression,
                expression.operator.source,
                expression.realType.name
            )
        }
        return Optional.of(expression.realType)
    }

    /** Checks the operand of the unary operator. */
    override fun visitPrefix(expression: PrefixExpression): Optional<Type> {
        val type = check(expression.right)
        if (expression.operator.type == TokenType.NOT && type !== PrimitiveType.BOOLEAN ||
            expression.operator.type != TokenType.NOT && !type.isNumeric
        ) {
            fail(expression, "operator.prefix_type")
        }
        return result(expression, type)
    }

    /** Resolves fields in sequence and records each receiver type. */
    override fun visitPropertyAccess(expression: PropertyAccessExpression): Optional<Type> {
        var receiver = expression.expression.accept(this).orElse(null) ?: return Optional.empty()
        val chain = mutableListOf(receiver)

        for (field in expression.identifiers) {
            val name = field.identifier.source
            val owner = receiver as? StructType
            val type = owner?.parameters?.firstOrNull { it.first == name }?.second
            if (type == null) {
                FieldNotPresentException().send(ixApi, file, field, name, receiver.name)
                return Optional.empty()
            }
            chain.add(type)
            receiver = type
        }

        expression.typeChain = chain
        return result(expression, receiver)
    }

    /** Infers the callable signature and determines which outer bindings to capture. */
    override fun visitLambda(expression: LambdaExpression): Optional<Type> {
        val expected = expectedType as? LambdaType
        val previous = currentContext
        val context = expression.body.context
        context.parent = previous
        val parameters = expression.parameters.mapIndexed { index, param ->
            val type = param.type?.let(::resolve)
                ?: expected?.parameters?.getOrNull(index)?.second
                ?: fail(expression, "lambda.parameter_type: ${param.name.source}")
            context.setVariableType(param.name.source, type)
            param.name.source to type
        }.toMutableList()
        val inferResult = expression.inferredReturn && (expected == null || expected.returnType is UnresolvedType)
        var returnType = when {
            inferResult -> UnresolvedType("<lambda-result>")
            expression.inferredReturn && expected != null -> expected.returnType
            else -> resolve(expression.returnType)
        }
        expression.captures = FreeVariables.of(expression).mapNotNull { name ->
            val type = previous.getVariable(name) ?: return@mapNotNull null
            val declaration = type is DefType || type is ConstructorType ||
                (type is StructType && previous.getType(name) === type)
            if (declaration) null else name to type
        }
        for ((name, type) in expression.captures) {
            context.addVariable(name, type)
        }
        val function = DefType("#lambda", parameters)
        function.returnType = returnType
        if (inferResult) {
            inferredLambdaReturns[function] = arrayListOf()
        }
        functionStack.push(function)
        currentContext = context
        try {
            expression.body.accept(this)
            if (inferResult) {
                val returns = inferredLambdaReturns.remove(function)!!
                if (!ControlFlow.exits(expression.body)) {
                    returns.add(PrimitiveType.UNIT)
                }
                returnType = common(returns)
                function.returnType = returnType
                // Recheck with the joined result, so returned literals and nested constructors
                // receive the same contextual conversions as an annotated lambda.
                expression.body.accept(this)
            }
            if (!ControlFlow.exits(expression.body)) {
                if (returnType.identity != PrimitiveType.UNIT) {
                    fail(
                        expression,
                        "lambda.missing_return"
                    )
                }
                expression.body.statements.add(
                    ReturnStatement(
                        expression.position,
                        UnitExpression(expression.position!!)
                    )
                )
            }
        } finally {
            inferredLambdaReturns.remove(function)
            currentContext = previous
            functionStack.pop()
        }
        return result(expression, LambdaType(parameters, returnType, TypeSyntax.interfaceFor(parameters.size)))
    }

    /** Returns no separate type for this variant access node. */
    override fun visitEnumAccess(expression: EnumAccessExpression): Optional<Type> {
        return Optional.empty()
    }

    /** Checks the result against the enclosing function or inferred lambda signature. */
    override fun visitReturnStmt(statement: ReturnStatement): Optional<Type> {
        if (functionStack.isEmpty()) {
            fail(statement, "return.outside_function")
        }
        val function = functionStack.peek()
        val inferred = inferredLambdaReturns[function]
        val actual = check(statement.expression!!, if (inferred == null) function.returnType else null)
        if (inferred != null) {
            inferred.add(actual)
        } else if (!typesMatch(function.returnType, actual)) {
            ReturnTypeMismatchException().send(
                ixApi,
                file,
                statement,
                function.name,
                function.returnType.name,
                actual.name
            )
        }
        return Optional.empty()
    }

    /** Skips the previously checked field declaration. */
    override fun visitStruct(statement: StructStatement): Optional<Type> {
        return Optional.empty()
    }

    /** Returns the resolved annotation type. */
    override fun visitTypeAlias(statement: TypeStatement): Optional<Type> {
        return Optional.of(resolve(statement))
    }

    /** Resolves and normalizes the alternatives. */
    override fun visitUnionType(statement: UnionTypeStatement): Optional<Type> {
        return Optional.of(UnionType.of(statement.types.map(::resolve)))
    }

    /** Checks the initializer and updates the binding's inferred type. */
    override fun visitVariable(statement: VariableStatement): Optional<Type> {
        val declared = statement.type.orElse(null)?.let(::resolve)
        val name = statement.name.source
        val type = checkInitializer(statement, name, statement.expression, declared)
        currentContext.setVariableType(name, type)
        return Optional.empty()
    }

    /** Checks the loop condition and body. */
    override fun visitWhile(statement: WhileStatement): Optional<Type> {
        if (check(statement.condition) !== PrimitiveType.BOOLEAN) {
            fail(statement.condition, "condition.expected_bool")
        }
        return statement.block.accept(this)
    }
}
