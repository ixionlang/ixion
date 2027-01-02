package com.kingmang.ixion.codegen

import com.kingmang.ixion.Visitor
import com.kingmang.ixion.api.Context
import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.api.IxFile
import com.kingmang.ixion.api.IxionConstant.Init
import com.kingmang.ixion.api.IxionConstant.IteratorType
import com.kingmang.ixion.api.IxionConstant.ListWrapperType
import com.kingmang.ixion.api.IxionConstant.ObjectType
import com.kingmang.ixion.api.IxionConstant.PublicStatic
import com.kingmang.ixion.ast.*
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.matching.PatternTest
import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.typechecker.BinaryRules
import com.kingmang.ixion.typechecker.Coercions
import com.kingmang.ixion.typechecker.ControlFlow
import com.kingmang.ixion.typechecker.Literals
import com.kingmang.ixion.typechecker.TagExpression
import com.kingmang.ixion.typechecker.TypeTags
import com.kingmang.ixion.types.ExternalType
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.TypeParameter
import com.kingmang.ixion.types.UnionType
import com.kingmang.ixion.types.UnresolvedType
import java.util.*
import org.apache.commons.lang3.NotImplementedException
import org.objectweb.asm.*
import org.objectweb.asm.commons.GeneratorAdapter
import org.objectweb.asm.commons.Method
import com.kingmang.ixion.types.Type as LanguageType

/** Translates checked syntax into JVM instructions using ASM. Nested functions have separate method contexts. */
class CodegenVisitor(
    private val api: IxApi,
    rootContext: Context?,
    private val source: IxFile,
    private val cw: ClassWriter
) : Visitor<Optional<ClassWriter>> {
    /** Module whose declarations supply JVM owners and names. */
    private val file = source.sourceFile

    /** Additional class writers for generated structures. */
    private val structWriters = mutableMapOf<StructType, ClassWriter>()

    /** Active method contexts, with the innermost function on top. */
    private val functionStack = Stack<MethodContext>()

    /** Instruction generator for the current method. */
    private val generator: GeneratorAdapter get() = functionStack.peek().ga

    /** Lexical scope used to resolve names at the emission site. */
    private var currentContext = rootContext

    /** Allocates distinct names for generated lambda bodies. */
    private var lambdaCounter = 0

    /** Returns the structure writers for output alongside the module class. */
    fun getStructWriters(): Map<StructType, ClassWriter> = structWriters

    /** Pushes the runtime encoding of a type onto the operand stack. */
    private fun emitTag(tag: TagExpression) {
        val ga = generator
        when (tag) {
            is TagExpression.Text -> ga.push(tag.value)
            is TagExpression.Parameter -> {
                val function = functionStack.peek()
                val index = function.generics.indexOf(tag.name)
                require(index >= 0) {
                    "Unbound runtime type parameter ${tag.name}"
                }
                ga.loadArg(function.tagArgument)
                ga.push(index)
                ga.arrayLoad(Type.getType(String::class.java))
            }

            is TagExpression.Union -> {
                ga.push(tag.alternatives.size)
                ga.newArray(Type.getType(String::class.java))
                for ((index, part) in tag.alternatives.withIndex()) {
                    ga.dup()
                    ga.push(index)
                    emitTag(part)
                    ga.arrayStore(Type.getType(String::class.java))
                }
                ga.invokeStatic(
                    Type.getType(RuntimeTypeTags::class.java),
                    Method("union", "([Ljava/lang/String;)Ljava/lang/String;")
                )
            }

            is TagExpression.Join -> {
                val builder = Type.getType(StringBuilder::class.java)
                ga.newInstance(builder)
                ga.dup()
                ga.invokeConstructor(builder, Method("<init>", "()V"))
                for (part in tag.parts) {
                    emitTag(part)
                    ga.invokeVirtual(
                        builder,
                        Method("append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;")
                    )
                }
                ga.invokeVirtual(builder, Method("toString", "()Ljava/lang/String;"))
            }
        }
    }

    /** Builds the runtime tag array for a generic invocation. */
    private fun emitTags(types: List<LanguageType>) {
        val ga = generator
        ga.push(types.size)
        ga.newArray(Type.getType(String::class.java))
        for ((index, type) in types.withIndex()) {
            ga.dup()
            ga.push(index)
            emitTag(TypeTags.expression(type))
            ga.arrayStore(Type.getType(String::class.java))
        }
    }

    /** Wraps a primitive stack value for use as an object. */
    private fun box(type: LanguageType) {
        val ga = generator
        if (type is PrimitiveType) JvmPrimitives.box(ga, type)
    }

    /** Converts an erased stack value to the representation required by its checked type. */
    private fun fromObject(type: LanguageType) {
        val ga = generator
        when (type) {
            is TypeParameter -> Unit
            is PrimitiveType -> if (type !== PrimitiveType.ANY && type !== PrimitiveType.NEVER) JvmPrimitives.unbox(ga, type)
            else -> ga.checkCast(Type.getType(type.descriptor))
        }
    }

    /** Builds the JVM signature including any hidden type arguments. */
    private fun functionDescriptor(type: DefType): String {
        type.native?.let { return it.descriptor }
        val descriptor = JvmTypeLayout.methodDescriptor(
            type.parameters.map { it.second.identity },
            type.returnType.identity
        )
        return if (!type.takesTypeTags) descriptor else descriptor.replace(")", "[Ljava/lang/String;)")
    }

    /** Constructs a tagged variant with its payload in declaration order. */
    private fun emitAdt(type: AdtType, variant: AdtVariant, args: List<Expression>) {
        val ga = generator
        val runtime = Type.getType(AdtValue::class.java)
        ga.newInstance(runtime)
        ga.dup()
        emitTag(TypeTags.expression(type))
        ga.push(variant.name)
        ga.push(args.size)
        ga.newArray(ObjectType)
        val fields = type.fields(variant)
        for (index in args.indices) {
            ga.dup()
            ga.push(index)
            args[index].accept(this)
            coerce(args[index].realType, fields[index].second)
            box(fields[index].second)
            ga.arrayStore(ObjectType)
        }
        ga.invokeConstructor(runtime, Method("<init>", "(Ljava/lang/String;Ljava/lang/String;[Ljava/lang/Object;)V"))
    }

    /** Convert an already evaluated stack value to its expected language type. */
    private fun coerce(from: LanguageType, to: LanguageType) {
        val ga = generator
        if (to === PrimitiveType.UNIT || from === PrimitiveType.NEVER) return
        if (to is TypeParameter) {
            box(from)
            return
        }
        if (to is UnionType) {
            if (from is UnionType) {
                val mapping = Coercions.unionMapping(to, from)
                if (mapping.isNotEmpty()) {
                    ga.push(mapping)
                    ga.invokeStatic(
                        Type.getType(UnionCoercions::class.java),
                        Method("convert", "(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;")
                    )
                }
            } else {
                val alternative = Coercions.unionTarget(to, from)
                coerce(from, alternative)
                if (alternative is PrimitiveType) {
                    JvmPrimitives.box(ga, alternative)
                }
            }
        } else if ((to === PrimitiveType.ANY || to is ExternalType && to.foundClass == Any::class.java) && from is PrimitiveType) {
            JvmPrimitives.box(ga, from)
        } else if (to is PrimitiveType && from is PrimitiveType && to != from && to.isNumeric && from.isNumeric) {
            JvmPrimitives.convert(ga, from, to)
        }
    }

    /** Loads the singleton unit value. */
    override fun visitUnit(expression: UnitExpression): Optional<ClassWriter> {
        generator.getStatic(
            Type.getType(UnitValue::class.java),
            "INSTANCE",
            Type.getType(UnitValue::class.java)
        )
        return Optional.empty()
    }

    /** Constructs a tagged tuple from its ordered components. */
    override fun visitTuple(expression: TupleExpression): Optional<ClassWriter> {
        val ga = generator
        val type = expression.tupleType
        val runtime = Type.getType(TupleValue::class.java)
        ga.newInstance(runtime)
        ga.dup()
        emitTag(TypeTags.expression(type))
        ga.push(expression.elements.size)
        ga.newArray(ObjectType)
        for ((index, element) in expression.elements.withIndex()) {
            ga.dup()
            ga.push(index)
            element.accept(this)
            box(element.realType)
            ga.arrayStore(ObjectType)
        }
        ga.invokeConstructor(runtime, Method("<init>", "(Ljava/lang/String;[Ljava/lang/Object;)V"))
        return Optional.empty()
    }

    /** Constructs the specialized payload-free variant. */
    override fun visitTypeApplication(expression: TypeApplicationExpression): Optional<ClassWriter> {
        val type = expression.adtType
        emitAdt(
            type,
            type.declaration.variants.first {
                it.name == expression.name.source.substringAfterLast("::")
            },
            emptyList()
        )
        return Optional.empty()
    }

    /** Constructs a new structure from retained and replaced fields. */
    override fun visitUpdate(expression: UpdateExpression): Optional<ClassWriter> {
        val ga = generator
        val type = expression.structType
        val raw = if (type is AppliedStructType) type.base else type
        expression.base.accept(this)
        val base = ga.newLocal(Type.getType(raw.descriptor))
        ga.storeLocal(base)
        val updates = linkedMapOf<String, Int>()
        for ((name, value) in expression.fields) {
            val rawField = raw.parameters.first { (parameterName, _) ->
                parameterName == name.source
            }
            val (_, expectedType) = type.parameters.first { (parameterName, _) ->
                parameterName == name.source
            }

            value.accept(this)
            coerce(value.realType, expectedType)

            val rawFieldType = rawField.second
            if (rawFieldType is TypeParameter) {
                box(expectedType)
            }

            val local = ga.newLocal(Type.getType(rawFieldType.descriptor))
            ga.storeLocal(local)
            updates[name.source] = local
        }
        ga.newInstance(Type.getType(raw.descriptor))
        ga.dup()
        for ((name, field) in raw.parameters) {
            val update = updates[name]
            if (update != null) {
                ga.loadLocal(update)
            } else {
                ga.loadLocal(base)
                val fieldIndex = raw.parameters.indexOfFirst { (parameterName, _) ->
                    parameterName == name
                }
                ga.push(fieldIndex)
                ga.invokeInterface(Type.getType(IxDataValue::class.java), Method("ixField", "(I)Ljava/lang/Object;"))
                fromObject(field)
            }
        }
        if (raw.hasGenerics()) {
            emitTag(TypeTags.expression(type))
        }
        val descriptor =
            raw.parameters.joinToString("") {
                it.second.descriptor
            } + if (raw.hasGenerics()) "Ljava/lang/String;" else ""
        ga.invokeConstructor(Type.getType(raw.descriptor), Method("<init>", "($descriptor)V"))
        return Optional.empty()
    }

    /** Emits the block statements followed by their result. */
    override fun visitBlockExpression(expression: BlockExpression): Optional<ClassWriter> {
        val previous = currentContext
        currentContext = expression.block.context
        expression.block.accept(this)
        if (!ControlFlow.exits(expression.block)) {
            if (expression.result == null) {
                visitUnit(UnitExpression(expression.position!!))
            } else {
                expression.result.accept(
                    this
                )
            }
        }
        currentContext = previous
        return Optional.empty()
    }

    /** Evaluates the subject once and selects the first matching branch whose optional guard passes. */
    override fun visitCaseExpression(expression: CaseExpression): Optional<ClassWriter> {
        val function = functionStack.peek()
        val ga = function.ga
        val branchLabels = List(expression.branches.size) { Label() }
        val noMatch = Label()
        val keys = caseKeys(expression)
        expression.subject.accept(this)
        val boxedSubject = if (keys == null) {
            box(expression.subject.realType)
            ga.newLocal(ObjectType).also { ga.storeLocal(it) }
        } else {
            val sortedIndices = keys.indices.sortedBy { keys[it] }
            ga.visitLookupSwitchInsn(
                branchLabels.last(),
                sortedIndices.map { keys[it] }.toIntArray(),
                sortedIndices.map { branchLabels[it] }.toTypedArray()
            )
            null
        }
        val result =
            if (expression.realType === PrimitiveType.NEVER) -1 else ga.newLocal(Type.getType(expression.realType.descriptor))
        val end = Label()
        val previousContext = currentContext
        val previousLocals = HashMap(function.localMap)
        for ((index, branch) in expression.branches.withIndex()) {
            ga.mark(branchLabels[index])
            currentContext = branch.context
            if (boxedSubject != null) {
                val next = branchLabels.getOrElse(index + 1) { noMatch }
                val plan = branch.plan!!
                ga.loadLocal(boxedSubject)
                ga.push(plan.encoded)
                emitTags(plan.tags)
                ga.invokeStatic(
                    Type.getType(MatchRuntime::class.java),
                    Method("matches", "(Ljava/lang/Object;Ljava/lang/String;[Ljava/lang/String;)Z")
                )
                ga.ifZCmp(GeneratorAdapter.EQ, next)
                for (binding in plan.bindings) {
                    ga.loadLocal(boxedSubject)
                    ga.push(binding.path)
                    ga.invokeStatic(
                        Type.getType(MatchRuntime::class.java),
                        Method("extract", "(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;")
                    )
                    fromObject(binding.type)
                    val local = ga.newLocal(Type.getType(binding.type.descriptor))
                    ga.storeLocal(local)
                    function.localMap[binding.name] = local
                }
                if (branch.guard != null) {
                    branch.guard.accept(this)
                    ga.ifZCmp(GeneratorAdapter.EQ, next)
                }
            }
            branch.body.accept(this)
            if (branch.body.realType !== PrimitiveType.NEVER) {
                coerce(branch.body.realType, expression.realType)
                ga.storeLocal(result)
                ga.goTo(end)
            }
            function.localMap.clear()
            function.localMap.putAll(previousLocals)
        }
        if (boxedSubject != null) {
            ga.mark(noMatch)
            ga.throwException(
                Type.getType(IllegalStateException::class.java),
                "Unreachable: checked case has no matching branch"
            )
        }
        ga.mark(end)
        if (result >= 0) {
            ga.loadLocal(result)
        }
        currentContext = previousContext
        return Optional.empty()
    }

    /** Finds integer keys for switch dispatch when the case branches permit it. */
    private fun caseKeys(expression: CaseExpression): List<Int>? {
        val branches = expression.branches
        if (expression.subject.realType !== PrimitiveType.INT || branches.size < 2 ||
            branches.last().pattern !is WildcardPattern || branches.any { it.guard != null }
        ) {
            return null
        }
        val keys = branches.dropLast(1).map { branch ->
            val literal = branch.plan!!.test as? PatternTest.Literal ?: return null
            if (literal.kind != "int") return null
            literal.text.toInt()
        }
        return keys.takeIf { it.toSet().size == it.size }
    }

    /** Dispatches the statement to its backend callback. */
    override fun visit(statement: Statement): Optional<ClassWriter> {
        return statement.accept(this)
    }

    /** Omits compile-time aliases from executable output. */
    override fun visitTypeAlias(statement: TypeAliasStatement): Optional<ClassWriter> {
        return Optional.empty()
    }

    /** Stores the converted right operand in the target binding. */
    override fun visitAssignExpr(expression: AssignExpression): Optional<ClassWriter> {
        // The checker only allows writes to mutable local names.
        val target = expression.left as IdentifierExpression
        expression.right.accept(this)
        coerce(expression.right.realType, target.realType)
        functionStack.peek().store(target.identifier.source)
        return Optional.empty()
    }

    /** Skips the malformed expression without emitting instructions. */
    override fun visitBad(expression: BadExpression): Optional<ClassWriter> {
        return Optional.empty()
    }

    /** Emits the selected binary operation with the required operand conversions. */
    override fun visitBinaryExpr(expression: BinaryExpression): Optional<ClassWriter> {
        val ga = generator
        val op = expression.operator.type
        when {
            op == TokenType.AND || op == TokenType.OR -> {
                val done = ga.newLabel()
                expression.left.accept(this)
                ga.dup()
                ga.ifZCmp(if (op == TokenType.AND) GeneratorAdapter.EQ else GeneratorAdapter.NE, done)
                ga.pop()
                expression.right.accept(this)
                ga.mark(done)
            }
            expression.realType == PrimitiveType.STRING -> emitConcatenation(ga, expression)
            else -> emitBinaryOperation(ga, expression)
        }
        return Optional.empty()
    }

    /** Emits string concatenation for the two operands. */
    private fun emitConcatenation(ga: GeneratorAdapter, expression: BinaryExpression) {
        val builder = Type.getType(StringBuilder::class.java)
        ga.newInstance(builder)
        ga.dup()
        ga.invokeConstructor(builder, Method(Init, "()V"))
        for (part in listOf(expression.left, expression.right)) {
            part.accept(this)
            val argument = Type.getType(part.realType.descriptor)
            ga.invokeVirtual(builder, Method("append", builder, arrayOf(argument)))
        }
        ga.invokeVirtual(builder, Method("toString", "()Ljava/lang/String;"))
    }

    /** Emits the arithmetic or logical instruction for a checked binary operator. */
    private fun emitBinaryOperation(ga: GeneratorAdapter, expression: BinaryExpression) {
        val op = expression.operator.type
        val left = expression.left.resolvedType<PrimitiveType>()
        val right = expression.right.resolvedType<PrimitiveType>()
        val target = when {
            op == TokenType.POW -> PrimitiveType.DOUBLE
            left.isNumeric -> BinaryRules.promote(left, right)
            else -> left
        }
        expression.left.accept(this)
        JvmPrimitives.convert(ga, left, target)
        expression.right.accept(this)
        JvmPrimitives.convert(ga, right, target)

        val type = Type.getType(target.descriptor)
        when (op) {
            TokenType.ADD -> ga.math(GeneratorAdapter.ADD, type)
            TokenType.SUB -> ga.math(GeneratorAdapter.SUB, type)
            TokenType.MUL -> ga.math(GeneratorAdapter.MUL, type)
            TokenType.DIV -> ga.math(GeneratorAdapter.DIV, type)
            TokenType.MOD -> ga.math(GeneratorAdapter.REM, type)
            TokenType.XOR -> ga.math(GeneratorAdapter.XOR, type)
            TokenType.POW -> {
                ga.invokeStatic(Type.getType(Math::class.java), Method("pow", "(DD)D"))
                JvmPrimitives.convert(ga, target, left)
            }
            else -> emitComparison(ga, op, type)
        }
        if (expression.realType == PrimitiveType.CHAR) ga.visitInsn(Opcodes.I2C)
    }

    /** Produces a boolean result from the comparison of two stack values. */
    private fun emitComparison(ga: GeneratorAdapter, op: TokenType, type: Type) {
        val condition = when (op) {
            TokenType.EQUAL -> GeneratorAdapter.EQ
            TokenType.NOTEQUAL -> GeneratorAdapter.NE
            TokenType.LT -> GeneratorAdapter.LT
            TokenType.GT -> GeneratorAdapter.GT
            TokenType.LE -> GeneratorAdapter.LE
            TokenType.GE -> GeneratorAdapter.GE
            else -> error("Expected comparison, got $op")
        }
        val matched = ga.newLabel()
        val done = ga.newLabel()
        ga.ifCmp(type, condition, matched)
        ga.push(false)
        ga.goTo(done)
        ga.mark(matched)
        ga.push(true)
        ga.mark(done)
    }

    /** Emits statements in order within the block's scope. */
    override fun visitBlockStmt(statement: BlockStatement): Optional<ClassWriter> {
        val previous = currentContext
        currentContext = statement.context
        try {
            for (child in statement.statements.filterNotNull()) child.accept(this)
        } finally {
            currentContext = previous
        }
        return Optional.empty()
    }

    /** Emits the selected invocation with arguments in source order. */
    override fun visitCall(expression: CallExpression): Optional<ClassWriter> {
        val ga = generator
        val callee = expression.item.realType
        when (callee) {
            is ConstructorType -> emitAdt(expression.resolvedType<AdtType>(), callee.variant, expression.arguments)
            is DefType -> {
                val parameters = callee.parameterTypes(expression.specialization)
                for ((index, argument) in expression.arguments.withIndex()) {
                    val expected = parameters[index]
                    argument.accept(this)
                    coerce(argument.realType, expected)
                    if (callee.parameters[index].second is TypeParameter) box(expected)
                }
                if (callee.takesTypeTags) {
                    emitTags(callee.generics.map(expression.specialization::getValue))
                }
                val method = Method(callee.methodName, functionDescriptor(callee))
                ga.invokeStatic(Type.getObjectType(callee.owner), method)
                if (callee.returnType is TypeParameter) {
                    fromObject(expression.realType)
                }
                if (callee.returnType === PrimitiveType.UNIT) {
                    visitUnit(
                        UnitExpression(
                            expression.position!!
                        )
                    )
                }
                if (callee.returnType === PrimitiveType.NEVER) {
                    ga.visitInsn(Opcodes.ACONST_NULL)
                    ga.throwException()
                }
            }

            is LambdaType -> {
                expression.item.accept(this)
                if (callee.parameters.size > 4) {
                    ga.push(callee.parameters.size)
                    ga.newArray(ObjectType)
                }
                for ((index, parameter) in callee.parameters.withIndex()) {
                    if (callee.parameters.size > 4) {
                        ga.dup()
                        ga.push(index)
                    }
                    val arg = expression.arguments[index]
                    arg.accept(this)
                    coerce(
                        arg.realType,
                        parameter.second
                    )
                    box(parameter.second)
                    if (callee.parameters.size > 4) {
                        ga.arrayStore(ObjectType)
                    }
                }
                ga.invokeInterface(Type.getType(callee.descriptor), Method("apply", callee.erasedApplyDescriptor()))
                if (callee.returnType === PrimitiveType.NEVER) {
                    ga.pop()
                    ga.visitInsn(Opcodes.ACONST_NULL)
                    ga.throwException()
                } else if (callee.returnType === PrimitiveType.UNIT) {
                    ga.pop()
                    visitUnit(UnitExpression(expression.position!!))
                } else {
                    fromObject(expression.realType)
                }
            }

            is StructType -> {
                val type = expression.resolvedType<StructType>()
                val raw = if (type is AppliedStructType) type.base else type
                ga.newInstance(Type.getType(raw.descriptor))
                ga.dup()
                for ((index, parameter) in raw.parameters.withIndex()) {
                    val arg = expression.arguments[index]
                    val expected = type.parameters[index].second
                    arg.accept(this)
                    coerce(arg.realType, expected)
                    if (parameter.second is TypeParameter) {
                        box(expected)
                    }
                }
                if (raw.hasGenerics()) {
                    emitTag(TypeTags.expression(type))
                }
                val descriptor =
                    raw.parameters.joinToString("") {
                        it.second.descriptor
                    } + if (raw.hasGenerics()) "Ljava/lang/String;" else ""
                ga.invokeConstructor(Type.getType(raw.descriptor), Method("<init>", "($descriptor)V"))
            }

            else -> error("Unexpected checked callee ${callee.name}")
        }
        return Optional.empty()
    }

    /** Produces no code for an omitted expression. */
    override fun visitEmpty(expression: EmptyExpression): Optional<ClassWriter> {
        return Optional.empty()
    }

    /** Creates an empty list with its runtime element tag. */
    override fun visitEmptyList(expression: EmptyListExpression): Optional<ClassWriter> {
        val ga = generator
        ga.newInstance(ListWrapperType)
        ga.dup()
        emitTag(TypeTags.expression(expression.elementType))
        ga.invokeConstructor(ListWrapperType, Method(Init, "(Ljava/lang/String;)V"))
        return Optional.empty()
    }

    /** Leaves variant construction to expression sites. */
    override fun visitEnum(statement: EnumStatement): Optional<ClassWriter> = Optional.empty()

    /** Emits the enclosed public declaration. */
    override fun visitExport(statement: ExportStatement): Optional<ClassWriter> {
        return statement.stmt.accept(this)
    }

    /** Evaluates the expression for its effects. */
    override fun visitExpressionStmt(statement: ExpressionStatement): Optional<ClassWriter> {
        statement.expression.accept(this)
        val type = statement.expression.realType
        if (statement.expression !is AssignExpression && type !is UnresolvedType && type !== PrimitiveType.NEVER) {
            val ga = generator
            if (Type.getType(type.descriptor).size == 2) {
                ga.pop2()
            } else {
                ga.pop()
            }
        }
        return Optional.empty()
    }

    /** Iterates over the source and binds each element before executing the body. */
    override fun visitFor(statement: ForStatement): Optional<ClassWriter> {
        val method = functionStack.peek()
        val ga = method.ga
        val startLabel = ga.newLabel()
        val endLabel = ga.newLabel()

        // Evaluate the iterable once and keep a distinct iterator for every loop.
        statement.expression.accept(this)
        if (statement.expression.realType === PrimitiveType.STRING) {
            ga.invokeStatic(
                Type.getType(DataIterables::class.java),
                Method("characters", "(Ljava/lang/String;)Ljava/lang/Iterable;")
            )
            ga.invokeInterface(Type.getType(Iterable::class.java), Method("iterator", "()Ljava/util/Iterator;"))
        }
        if (statement.expression.realType is ListType) {
            ga.checkCast(ListWrapperType)
            ga.invokeVirtual(ListWrapperType, Method("iterator", "()Ljava/util/Iterator;"))
        }
        val iteratorIndex = ga.newLocal(IteratorType)
        ga.storeLocal(iteratorIndex, IteratorType)
        ga.mark(startLabel)
        ga.loadLocal(iteratorIndex, IteratorType)
        ga.invokeInterface(IteratorType, Method("hasNext", "()Z"))
        ga.ifZCmp(GeneratorAdapter.EQ, endLabel)
        ga.loadLocal(iteratorIndex, IteratorType)
        ga.invokeInterface(IteratorType, Method("next", "()Ljava/lang/Object;"))

        val elementType = when (val exprType = statement.expression.realType) {
            PrimitiveType.STRING -> PrimitiveType.CHAR
            is ListType -> exprType.element
            else -> PrimitiveType.INT
        }
        fromObject(elementType)
        val name = statement.name.source
        val previous = method.localMap[name]
        statement.localExprIndex = method.declare(name, Type.getType(elementType.descriptor))
        statement.block.accept(this)
        if (previous == null) method.localMap.remove(name) else method.localMap[name] = previous
        ga.goTo(startLabel)
        ga.mark(endLabel)
        return Optional.empty()
    }

    /** Generates the method for the resolved function signature. */
    override fun visitFunctionStmt(statement: DefStatement): Optional<ClassWriter> {
        val function = requireNotNull(statement.functionType)
        val method = if (function.name == "main") {
            Method("main", "([Ljava/lang/String;)V")
        } else {
            Method(function.methodName, functionDescriptor(function))
        }
        val generator = GeneratorAdapter(PublicStatic, method, null, null, cw)
        val context = MethodContext(generator, function.parameters, function.generics, function.returnType)
        emitBody(context, requireNotNull(statement.body))
        return Optional.empty()
    }

    /** Emits the body in its current method context. */
    private fun emitBody(method: MethodContext, body: BlockStatement, prepare: () -> Unit = {}) {
        functionStack.push(method)
        try {
            prepare()
            body.accept(this)
            method.ga.endMethod()
        } finally {
            functionStack.pop()
        }
    }

    /** Preserves the grouping of the enclosed expression. */
    override fun visitGroupingExpr(expression: GroupingExpression): Optional<ClassWriter> {
        expression.expression.accept(this)
        return Optional.empty()
    }

    /** Emits a reference to the resolved binding. */
    override fun visitIdentifierExpr(expression: IdentifierExpression): Optional<ClassWriter> {
        val function = functionStack.peek()
        val name = expression.identifier.source
        val declaration = currentContext!!.getVariable(name)
        if (declaration is ConstructorType && declaration.variant.fields.isEmpty()) {
            emitAdt(expression.resolvedType<AdtType>(), declaration.variant, emptyList())
            return Optional.empty()
        }
        function.load(name)
        return Optional.empty()
    }

    /** Branches on the condition and emits the selected paths. */
    override fun visitIf(statement: IfStatement): Optional<ClassWriter> {
        val ga = generator
        val end = Label()
        val otherwise = Label()
        val previous = currentContext
        statement.condition.accept(this)
        ga.ifZCmp(GeneratorAdapter.EQ, otherwise)
        statement.trueBlock.accept(this)
        ga.goTo(end)
        ga.mark(otherwise)
        statement.falseStatement?.accept(this)
        ga.mark(end)
        currentContext = previous
        return Optional.empty()
    }

    /** Emits no runtime operation for a resolved import. */
    override fun visitUse(statement: UseStatement): Optional<ClassWriter> {
        return Optional.empty()
    }

    /** Emits indexed access using the checked receiver type. */
    override fun visitIndexAccess(expression: IndexAccessExpression): Optional<ClassWriter> {
        val ga = generator
        expression.left.accept(this)
        if (expression.left.realType == PrimitiveType.STRING) {
            expression.right.accept(this)
            ga.dup()
            ga.push(1)
            ga.math(GeneratorAdapter.ADD, Type.INT_TYPE)
            ga.invokeVirtual(Type.getType(String::class.java), Method("substring", "(II)Ljava/lang/String;"))
        } else {
            expression.right.accept(this)
            ga.invokeStatic(
                Type.getType(com.kingmang.ixion.modules.Prelude::class.java),
                Method("get", "(" + ListWrapperType!!.descriptor + "I)Lcom/kingmang/ixion/runtime/AdtValue;")
            )
        }
        return Optional.empty()
    }

    /** Emits the constant corresponding to the literal token. */
    override fun visitLiteralExpr(expression: LiteralExpression): Optional<ClassWriter> {
        val ga = generator
        when (val value = Literals.decode(expression.literal)) {
            is Char -> ga.push(value.code)
            is Int -> ga.push(value)
            is Float -> ga.push(value)
            is Double -> ga.push(value)
            is Boolean -> ga.push(value)
            is String -> ga.push(value)
            else -> error("Unsupported literal $value")
        }
        return Optional.empty()
    }

    /** Builds a tagged list from the evaluated elements. */
    override fun visitLiteralList(expression: LiteralListExpression): Optional<ClassWriter> {
        val ga = generator
        ga.newInstance(ListWrapperType)
        ga.dup()
        val content = expression.elementType
        ga.push(expression.entries.size)
        ga.newArray(ObjectType)
        for ((index, entry) in expression.entries.withIndex()) {
            ga.dup()
            ga.push(index)
            entry.accept(this)
            coerce(entry.realType, content)
            box(content)
            ga.arrayStore(ObjectType)
        }
        ga.invokeStatic(Type.getType(Arrays::class.java), Method("asList", "([Ljava/lang/Object;)Ljava/util/List;"))
        emitTag(TypeTags.expression(content))
        ga.invokeConstructor(ListWrapperType, Method(Init, "(Ljava/util/Collection;Ljava/lang/String;)V"))
        return Optional.empty()
    }

    /** Emits no separate instructions for the module qualifier. */
    override fun visitModuleAccess(expression: ModuleAccessExpression): Optional<ClassWriter> {
        return Optional.empty()
    }

    /** Rejects standalone parameter emission outside a method signature. */
    override fun visitParameterStmt(statement: ParameterStatement): Optional<ClassWriter> {
        throw NotImplementedException("method not implemented")
    }

    /** Preserves the old value while updating the binding. */
    override fun visitPostfixExpr(expression: PostfixExpression): Optional<ClassWriter> {
        val ga = generator
        expression.expression.accept(this)
        val type = expression.resolvedType<PrimitiveType>()
        val operand = Type.getType(type.descriptor)
        if (operand.size == 2) ga.dup2() else ga.dup()
        JvmPrimitives.pushOne(ga, type)
        val increment = expression.operator.type == TokenType.PLUSPLUS
        ga.math(if (increment) GeneratorAdapter.ADD else GeneratorAdapter.SUB, operand)
        if (type == PrimitiveType.CHAR) ga.visitInsn(Opcodes.I2C)
        val target = expression.expression as IdentifierExpression
        functionStack.peek().store(target.identifier.source)
        return Optional.empty()
    }

    /** Applies the prefix operator to its operand. */
    override fun visitPrefix(expression: PrefixExpression): Optional<ClassWriter> {
        val ga = generator

        expression.right.accept(this)

        val t = expression.right.realType
        if (expression.operator.type == TokenType.SUB && t is PrimitiveType) {
            ga.math(GeneratorAdapter.NEG, Type.getType(t.descriptor))
            expression.realType = t
        }
        if (expression.operator.type == TokenType.NOT) {
            ga.not()
        }

        return Optional.empty()
    }

    /** Reads fields in order using the resolved receiver chain. */
    override fun visitPropertyAccess(expression: PropertyAccessExpression): Optional<ClassWriter> {
        val ga = generator
        expression.expression.accept(this)
        for (index in expression.identifiers.indices) {
            val type = expression.ownerTypeAt(index)
            val raw = if (type is AppliedStructType) type.base else type
            val name = expression.identifiers[index].identifier.source
            val field = raw.parameters.first {
                it.first == name
            }.second
            ga.push(raw.parameters.indexOfFirst {
                it.first == name
            })
            ga.invokeInterface(Type.getType(IxDataValue::class.java), Method("ixField", "(I)Ljava/lang/Object;"))
            fromObject(expression.typeChain[index + 1])
        }
        return Optional.empty()
    }

    /** Builds a callable value with its captured bindings. */
    override fun visitLambda(expression: LambdaExpression): Optional<ClassWriter> {
        val lambdaType = expression.lambdaType
        val outer = functionStack.peek()
        val owner = source.fullRelativePath
        val methodName = "lambda$" + lambdaCounter++
        val captures = expression.captures
        val generic = outer.generics.toMutableList()
        val hidden = if (generic.isEmpty()) "" else "[Ljava/lang/String;"
        val variadic = lambdaType.parameters.size > 4
        val unit = lambdaType.returnType === PrimitiveType.UNIT
        val physicalResult = if (unit || variadic) PrimitiveType.ANY else lambdaType.returnType
        val captureDescriptor = captures.joinToString("") {
            it.second.descriptor
        } + hidden
        val formalDescriptor =
            if (variadic) "[Ljava/lang/Object;" else lambdaType.parameters.joinToString("") {
                it.second.descriptor
            }
        val descriptor = "($captureDescriptor$formalDescriptor)${physicalResult.descriptor}"
        val access = Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC or Opcodes.ACC_SYNTHETIC
        val method = cw.visitMethod(access, methodName, descriptor, null, null)
        val physicalParameters = buildList {
            addAll(captures)
            if (generic.isNotEmpty()) add("__ixTypes" to ExternalType(Array<String>::class.java.name))
            if (!variadic) addAll(lambdaType.parameters)
        }
        val generator = GeneratorAdapter(method, access, methodName, descriptor)
        val implementation = MethodContext(
            generator, physicalParameters, generic, physicalResult,
            tagArgument = captures.size,
            bridgeVoidToObject = unit
        )
        emitBody(implementation, expression.body) {
            if (variadic) {
                val arrayIndex = physicalParameters.size
                for ((index, parameter) in lambdaType.parameters.withIndex()) {
                    generator.loadArg(arrayIndex)
                    generator.push(index)
                    generator.arrayLoad(ObjectType)
                    fromObject(parameter.second)
                    implementation.declare(parameter.first, Type.getType(parameter.second.descriptor))
                }
            }
        }

        for ((name, _) in captures) outer.load(name)
        val outerGenerator = outer.ga
        if (generic.isNotEmpty()) {
            outerGenerator.loadArg(outer.tagArgument)
        }
        val bootstrap = Handle(
            Opcodes.H_INVOKESTATIC,
            "java/lang/invoke/LambdaMetafactory",
            "metafactory",
            "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;",
            false
        )
        val handle = Handle(Opcodes.H_INVOKESTATIC, owner, methodName, descriptor, false)
        outerGenerator.invokeDynamic(
            "apply", "($captureDescriptor)${lambdaType.descriptor}", bootstrap,
            Type.getMethodType(lambdaType.erasedApplyDescriptor()), handle,
            Type.getMethodType(
                if (variadic) lambdaType.erasedApplyDescriptor() else lambdaInstantiationDescriptor(
                    lambdaType
                )
            )
        )
        emitTag(TypeTags.expression(lambdaType))
        outerGenerator.invokeStatic(
            Type.getType(FunctionTags::class.java),
            Method("register", "(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;")
        )
        outerGenerator.checkCast(Type.getType(lambdaType.descriptor))
        return Optional.empty()
    }

    /** Emits no standalone instructions for this variant access node. */
    override fun visitEnumAccess(expression: EnumAccessExpression): Optional<ClassWriter> {
        return Optional.empty()
    }

    /** Returns the converted result from the enclosing function. */
    override fun visitReturnStmt(statement: ReturnStatement): Optional<ClassWriter> {
        val function = functionStack.peek()
        val ga = function.ga
        if (statement.expression !is EmptyExpression) {
            statement.expression!!.accept(this)
            coerce(statement.expression.realType, function.returnType)
            if (function.returnType === PrimitiveType.UNIT) {
                ga.pop()
            }
            ga.visitInsn(JvmTypeLayout.result(function.returnType.identity).returnOpcode)
        } else if (function.bridgeVoidToObject) {
            ga.visitInsn(Opcodes.ACONST_NULL)
            ga.visitInsn(Opcodes.ARETURN)
        } else {
            ga.visitInsn(Opcodes.RETURN)
        }
        return Optional.empty()
    }

    /** Generates a class for the structure and its ordered fields. */
    override fun visitStruct(statement: StructStatement): Optional<ClassWriter> {
        val innerCw = ClassWriter(FLAGS)
        val structType = currentContext!!.getVariableTyped<StructType>(statement.name.source)

        val name = structType!!.name
        val innerName = source.fullRelativePath + "$" + name

        innerCw.visit(
            CLASS_VERSION,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            innerName,
            null,
            "java/lang/Object",
            arrayOf("com/kingmang/ixion/runtime/IxDataValue")
        )
        val innerFlags = PublicStatic or Opcodes.ACC_FINAL
        cw.visitInnerClass(innerName, source.fullRelativePath, name, innerFlags)
        innerCw.visitInnerClass(innerName, source.fullRelativePath, name, innerFlags)

        val fields = structType.parameters
        val fieldAccess = Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL
        for ((field, type) in fields) {
            innerCw.visitField(fieldAccess, field, type.descriptor, null, null).visitEnd()
        }

        if (structType.hasGenerics()) {
            innerCw.visitField(
                Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL,
                "__ixType",
                "Ljava/lang/String;",
                null,
                null
            ).visitEnd()
        }
        val tagDescriptor = if (structType.hasGenerics()) "Ljava/lang/String;" else ""
        val parameters = fields.joinToString("") { it.second.descriptor }
        val constructor = Method(Init, "($parameters$tagDescriptor)V")
        val ga = GeneratorAdapter(Opcodes.ACC_PUBLIC, constructor, null, null, innerCw)
        val owner = Type.getObjectType(innerName)
        ga.loadThis()
        ga.invokeConstructor(ObjectType, Method(Init, "()V"))
        fields.forEachIndexed { index, (field, type) ->
            ga.loadThis()
            ga.loadArg(index)
            ga.putField(owner, field, Type.getType(type.descriptor))
        }

        if (structType.hasGenerics()) {
            ga.loadThis()
            ga.loadArg(structType.parameters.size)
            ga.putField(Type.getObjectType(innerName), "__ixType", Type.getType(String::class.java))
        }
        ga.returnValue()
        ga.endMethod()

        val typeMethod = innerCw.visitMethod(Opcodes.ACC_PUBLIC, "ixType", "()Ljava/lang/String;", null, null)
        val typeGa = GeneratorAdapter(typeMethod, Opcodes.ACC_PUBLIC, "ixType", "()Ljava/lang/String;")
        if (structType.hasGenerics()) {
            typeGa.loadThis()
            typeGa.getField(
                Type.getObjectType(innerName),
                "__ixType",
                Type.getType(String::class.java)
            )
        } else {
            typeGa.push(TypeTags.constant(structType))
        }
        typeGa.returnValue()
        typeGa.endMethod()
        val fieldMethod = innerCw.visitMethod(Opcodes.ACC_PUBLIC, "ixField", "(I)Ljava/lang/Object;", null, null)
        val fieldGa = GeneratorAdapter(fieldMethod, Opcodes.ACC_PUBLIC, "ixField", "(I)Ljava/lang/Object;")
        for ((index, field) in structType.parameters.withIndex()) {
            val next = Label()
            fieldGa.loadArg(0)
            fieldGa.push(index)
            fieldGa.ifICmp(GeneratorAdapter.NE, next)
            fieldGa.loadThis()
            val (fieldName, fieldType) = field
            fieldGa.getField(
                Type.getObjectType(innerName),
                fieldName,
                Type.getType(fieldType.descriptor)
            )
            if (fieldType is PrimitiveType) {
                JvmPrimitives.box(fieldGa, fieldType)
            }
            fieldGa.returnValue()
            fieldGa.mark(next)
        }
        fieldGa.throwException(Type.getType(IndexOutOfBoundsException::class.java), "Invalid product field")
        fieldGa.endMethod()

        BytecodeGenerator.addToString(innerCw, structType, owner)

        this.structWriters[structType] = innerCw

        return Optional.of(innerCw)
    }

    /** Rejects standalone emission of a type annotation. */
    override fun visitTypeAlias(statement: TypeStatement): Optional<ClassWriter> {
        throw NotImplementedException("method not implemented")
    }

    /** Emits no separate runtime declaration for a union. */
    override fun visitUnionType(statement: UnionTypeStatement): Optional<ClassWriter> {
        return Optional.empty()
    }

    /** Initializes storage for the new binding. */
    override fun visitVariable(statement: VariableStatement): Optional<ClassWriter> {
        val name = statement.identifier()
        val type = requireNotNull(currentContext?.getVariable(name))
        statement.expression.accept(this)
        coerce(statement.expression.realType, type)
        statement.localIndex = functionStack.peek().declare(name, Type.getType(type.descriptor))

        if (statement.expression is PostfixExpression) {
            statement.expression.localIndex = statement.localIndex
        }

        return Optional.empty()
    }

    /** Rechecks the condition before each iteration. */
    override fun visitWhile(statement: WhileStatement): Optional<ClassWriter> {
        val ga = generator
        val test = ga.mark()
        val done = ga.newLabel()
        statement.condition.accept(this)
        ga.ifZCmp(GeneratorAdapter.EQ, done)
        statement.block.accept(this)
        ga.goTo(test)
        ga.mark(done)
        return Optional.empty()
    }

    companion object {
        /** ASM flags used when building class files. */
        @JvmStatic
        val FLAGS: Int = ClassWriter.COMPUTE_FRAMES + ClassWriter.COMPUTE_MAXS

        /** Class file version targeted by the bytecode backend. */
        @JvmStatic
        val CLASS_VERSION: Int = 61

        /** Builds the descriptor used to instantiate a lambda at its call site. */
        private fun lambdaInstantiationDescriptor(lambdaType: LambdaType): String {
            val params = lambdaType.parameters.joinToString("") {
                boxedDescriptor(it.second)
            }
            val returnDescriptor =
                if (lambdaType.returnType === PrimitiveType.UNIT) "Ljava/lang/Object;" else boxedDescriptor(lambdaType.returnType)
            return "($params)$returnDescriptor"
        }

        /** Returns the object descriptor used at a boxed function boundary. */
        private fun boxedDescriptor(type: LanguageType): String {
            return when (type) {
                PrimitiveType.INT -> "Ljava/lang/Integer;"
                PrimitiveType.FLOAT -> "Ljava/lang/Float;"
                PrimitiveType.DOUBLE -> "Ljava/lang/Double;"
                PrimitiveType.BOOLEAN -> "Ljava/lang/Boolean;"
                PrimitiveType.CHAR -> "Ljava/lang/Character;"
                else -> type.descriptor
            }
        }
    }
}
