package com.kingmang.ixion.typechecker

import com.kingmang.ixion.codegen.foundClass
import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.types.ExternalType
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.TupleType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter
import com.kingmang.ixion.types.UnionType

/** A tag is a type expression; generic leaves are reified arguments of the enclosing function. */
sealed interface TagExpression {
    /** Literal fragment of a runtime type tag. */
    data class Text(val value: String) : TagExpression

    /** Reference to a type argument supplied by the enclosing function. */
    data class Parameter(val name: String) : TagExpression

    /** Fragments concatenated in order to form a compound tag. */
    data class Join(val parts: List<TagExpression>) : TagExpression

    /** Alternatives normalized after runtime parameters have been substituted. */
    data class Union(val alternatives: List<TagExpression>) : TagExpression
}

/** Builds runtime type descriptions for generated code and native bindings. */
object TypeTags {
    /** Decomposes a type into constant fragments and runtime parameter references. */
    fun expression(type: Type): TagExpression {
        fun combine(prefix: String, args: List<Type>, suffix: String) = TagExpression.Join(
            listOf(TagExpression.Text(prefix)) + args.flatMapIndexed { i, arg ->
                (if (i == 0) emptyList() else listOf(TagExpression.Text(","))) + expression(arg)
            } + TagExpression.Text(suffix))
        return when (type) {
            is TypeParameter -> TagExpression.Parameter(type.name)
            is AdtType -> combine(
                "${type.declaration.id.module}::${type.declaration.id.name}" + if (type.arguments.isEmpty()) "" else "[",
                type.arguments,
                if (type.arguments.isEmpty()) "" else "]"
            )

            is AppliedStructType -> combine(
                "${type.declarationId.module}::${type.declarationId.name}[",
                type.arguments,
                "]"
            )

            is StructType -> TagExpression.Text("${type.declarationId.module}::${type.declarationId.name}")
            is TupleType -> combine("(", type.elements, ")")
            is ListType -> TagExpression.Join(listOf(expression(type.element), TagExpression.Text("[]")))
            is LambdaType -> TagExpression.Join(
                listOf(
                    combine("(", type.parameters.map {
                        it.second
                    }, ")=>"),
                    expression(type.returnType)
                )
            )

            is UnionType -> TagExpression.Union(type.alternatives.map(::expression))
            is ExternalType -> TagExpression.Text(if (type.foundClass == Any::class.java) "any" else type.name)
            is PrimitiveType -> TagExpression.Text(if (type == PrimitiveType.BOOLEAN) "bool" else type.name.lowercase())
            else -> TagExpression.Text(type.name)
        }
    }

    /** Renders a tag with placeholders for any unresolved generic parameters. */
    fun constant(type: Type): String {
        fun render(tag: TagExpression): String = when (tag) {
            is TagExpression.Text -> tag.value
            is TagExpression.Parameter -> "${tag.name}@parameter"
            is TagExpression.Join -> tag.parts.joinToString("") {
                render(it)
            }
            is TagExpression.Union -> RuntimeTypeTags.union(tag.alternatives.map {
                render(it)
            }.toTypedArray())
        }
        return render(expression(type))
    }
}
