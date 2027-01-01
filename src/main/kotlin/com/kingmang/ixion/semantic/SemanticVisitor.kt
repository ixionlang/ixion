package com.kingmang.ixion.semantic

import com.kingmang.ixion.Visitor
import com.kingmang.ixion.api.Context
import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.api.IxFile
import com.kingmang.ixion.api.IxionConstant.Mutability
import com.kingmang.ixion.ast.*
import com.kingmang.ixion.exception.*
import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.typechecker.BuiltinNames
import com.kingmang.ixion.typechecker.Literals.typeOf
import com.kingmang.ixion.typechecker.TypeSyntax
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter
import com.kingmang.ixion.types.UnionType
import com.kingmang.ixion.types.UnresolvedType
import java.util.Optional

/** Binds local names after DeclarationCollector has registered module declarations. */
class SemanticVisitor(
    private val ixApi: IxApi,
    private val rootContext: Context,
    private val source: IxFile
) : Visitor<Optional<Type>> {
    private var currentContext = rootContext

    private inline fun inScope(context: Context, visit: () -> Unit) {
        val parent = currentContext
        if (context !== parent) context.parent = parent
        currentContext = context
        try {
            visit()
        } finally {
            currentContext = parent
        }
    }

    override fun visitUnit(expression: UnitExpression): Optional<Type> {
        expression.realType = PrimitiveType.UNIT
        return Optional.of(PrimitiveType.UNIT)
    }

    override fun visitTuple(expression: TupleExpression): Optional<Type> {
        expression.elements.forEach {
            it.accept(this)
        }
        return Optional.empty()
    }

    override fun visitTypeApplication(expression: TypeApplicationExpression): Optional<Type> = Optional.empty()
    override fun visitUpdate(expression: UpdateExpression): Optional<Type> {
        expression.base.accept(this)
        expression.fields.forEach {
            it.second.accept(this)
        }
        return Optional.empty()
    }

    override fun visitBlockExpression(expression: BlockExpression): Optional<Type> {
        inScope(expression.block.context) {
            expression.block.accept(this)
            expression.result?.accept(this)
        }
        return Optional.empty()
    }

    override fun visitCaseExpression(expression: CaseExpression): Optional<Type> {
        expression.subject.accept(this)
        for (branch in expression.branches) {
            inScope(branch.context) {
                for (binding in branch.pattern.bindings()) {
                    currentContext.addVariable(binding.source, UnresolvedType())
                }
                branch.guard?.accept(this)
                branch.body.block.accept(this)
                branch.body.result?.accept(this)
            }
        }
        return Optional.empty()
    }

    override fun visit(statement: Statement): Optional<Type> {
        return statement.accept(this)
    }

    override fun visitTypeAlias(statement: TypeAliasStatement): Optional<Type> {
        if (currentContext !== rootContext) {
            val type = statement.typeStmt.accept(this).orElseThrow()
            currentContext.addType(statement.identifier.source, type)
        }
        return Optional.empty()
    }

    override fun visitAssignExpr(expression: AssignExpression): Optional<Type> {
        expression.left.accept(this)
        expression.right.accept(this)

        val target = expression.left as? IdentifierExpression ?: return Optional.empty()
        val name = target.identifier.source
        if (currentContext.getVariableMutability(name) == Mutability.IMMUTABLE) {
            MutabilityException().send(ixApi, source.sourceFile, target, name)
        }
        return Optional.empty()
    }

    override fun visitBad(expression: BadExpression): Optional<Type> {
        return Optional.empty()
    }

    override fun visitBinaryExpr(expression: BinaryExpression): Optional<Type> {
        expression.left.accept(this)
        expression.right.accept(this)
        return Optional.empty()
    }

    override fun visitBlockStmt(statement: BlockStatement): Optional<Type> {
        inScope(statement.context) {
            var returned = false
            for (child in statement.statements.filterNotNull()) {
                if (returned) UnreachableException().send(ixApi, source.sourceFile, child)
                child.accept(this)
                returned = returned || child is ReturnStatement
            }
        }
        return Optional.empty()
    }

    override fun visitCall(expression: CallExpression): Optional<Type> {
        expression.item.accept(this)
        expression.arguments.forEach { it.accept(this) }
        return Optional.empty()
    }

    override fun visitEmpty(expression: EmptyExpression): Optional<Type> {
        return Optional.empty()
    }

    override fun visitEmptyList(expression: EmptyListExpression): Optional<Type> {
        val bt = BuiltinNames.lookup(expression.tokenType.source)
        val lt = ListType(bt!!)
        expression.realType = lt
        return Optional.of(lt)
    }

    override fun visitEnum(statement: EnumStatement): Optional<Type> {
        return Optional.empty()
    }

    override fun visitExport(statement: ExportStatement): Optional<Type> {
        statement.stmt.accept(this)
        return Optional.empty()
    }

    override fun visitExpressionStmt(statement: ExpressionStatement): Optional<Type> {
        return statement.expression.accept(this)
    }

    override fun visitFor(statement: ForStatement): Optional<Type> {
        statement.expression.accept(this)
        statement.block.context.addVariable(statement.name.source, UnresolvedType())
        return statement.block.accept(this)
    }

    override fun visitFunctionStmt(statement: DefStatement): Optional<Type> {
        if (currentContext !== rootContext) {
            ImplementationException().send(ixApi, source.sourceFile, statement, "Nested function declarations are not supported.")
            return Optional.empty()
        }
        val function = statement.functionType ?: return Optional.empty()
        val body = requireNotNull(statement.body)
        inScope(body.context) {
            function.generics.forEachIndexed { index, name ->
                currentContext.addType(name, TypeParameter(function.declarationId, index, name))
            }
            for ((name, type) in function.parameters) {
                currentContext.addVariableOrError(ixApi, name, type, source.sourceFile, statement)
            }
            body.accept(this)
        }
        return Optional.of(function)
    }

    override fun visitGroupingExpr(expression: GroupingExpression): Optional<Type> {
        expression.expression.accept(this)
        return Optional.empty()
    }

    override fun visitIdentifierExpr(expression: IdentifierExpression): Optional<Type> {
        return Optional.ofNullable(currentContext.getVariable(expression.identifier.source))
    }

    override fun visitIf(statement: IfStatement): Optional<Type> {
        statement.condition.accept(this)
        statement.trueBlock.accept(this)
        statement.falseStatement?.accept(this)
        return Optional.empty()
    }

    override fun visitUse(statement: UseStatement): Optional<Type> {
        // Built-in imports and module signatures are registered by DeclarationCollector.
        return Optional.empty()
    }

    override fun visitIndexAccess(expression: IndexAccessExpression): Optional<Type> {
        expression.left.accept(this)
        expression.right.accept(this)
        return Optional.empty()
    }

    override fun visitLiteralExpr(expression: LiteralExpression): Optional<Type> {
        val t = typeOf(expression.literal.type)
        expression.realType = t
        return Optional.ofNullable(t)
    }

    override fun visitLiteralList(expression: LiteralListExpression): Optional<Type> {
        for (entry in expression.entries) {
            entry.accept(this)
        }
        return Optional.empty()
    }

    override fun visitModuleAccess(expression: ModuleAccessExpression): Optional<Type> {
        expression.foreign.accept(this)
        return Optional.empty()
    }

    override fun visitParameterStmt(statement: ParameterStatement): Optional<Type> {
        return Optional.empty()
    }

    override fun visitPostfixExpr(expression: PostfixExpression): Optional<Type> {
        expression.expression.accept(this)
        return Optional.empty()
    }

    override fun visitPrefix(expression: PrefixExpression): Optional<Type> {
        expression.right.accept(this)
        return Optional.empty()
    }

    override fun visitPropertyAccess(expression: PropertyAccessExpression): Optional<Type> {
        expression.expression.accept(this)
        return Optional.empty()
    }

    override fun visitLambda(expression: LambdaExpression): Optional<Type> {
        val parameters = expression.parameters.map { parameter ->
            val type = parameter.type?.accept(this)?.orElse(null) ?: UnresolvedType()
            expression.body.context.addVariable(parameter.name.source, type)
            parameter.name.source to type
        }
        val result = expression.returnType.accept(this).orElseGet { UnresolvedType() }
        val lambda = LambdaType(parameters.toMutableList(), result, TypeSyntax.interfaceFor(parameters.size))
        expression.realType = lambda
        expression.body.accept(this)
        return Optional.of(lambda)
    }

    override fun visitEnumAccess(expression: EnumAccessExpression): Optional<Type> {
        return Optional.empty()
    }

    override fun visitReturnStmt(statement: ReturnStatement): Optional<Type> {
        statement.expression!!.accept(this)
        return Optional.empty()
    }

    override fun visitStruct(statement: StructStatement): Optional<Type> {
        return Optional.ofNullable(currentContext.getType(statement.name.source))
    }

    override fun visitTypeAlias(statement: TypeStatement): Optional<Type> {
        return Optional.of(
            TypeSyntax.resolve(
                statement,
                { name, _ ->
                    currentContext.getType(name) ?: UnresolvedType(name)
                }, {})
        )
    }

    override fun visitUnionType(statement: UnionTypeStatement): Optional<Type> {
        return Optional.of(UnionType.of(statement.types.map { it.accept(this).orElseThrow() }))
    }

    override fun visitVariable(statement: VariableStatement): Optional<Type> {
        if (currentContext === rootContext && statement.mutable) {
            FeatureException().send(ixApi, source.sourceFile, statement, "mutation.module_var: use let without mut at module scope")
        }
        val initial = statement.expression.accept(this)
        val declared = statement.type.flatMap { it.accept(this) }
        val type = declared.or { initial }.orElseGet { UnresolvedType() }
        val name = statement.name.source
        currentContext.addVariableOrError(ixApi, name, type, source.sourceFile, statement)
        if (statement.mutable) currentContext.setVariableMutability(name, Mutability.MUTABLE)
        return Optional.empty()
    }

    override fun visitWhile(statement: WhileStatement): Optional<Type> {
        statement.condition.accept(this)
        return statement.block.accept(this)
    }
}
