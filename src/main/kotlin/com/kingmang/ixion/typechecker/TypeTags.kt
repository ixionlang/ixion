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
    data class Text(val value: String) : TagExpression
    data class Parameter(val name: String) : TagExpression
    data class Join(val parts: List<TagExpression>) : TagExpression
    data class Union(val alternatives: List<TagExpression>) : TagExpression
}

object TypeTags {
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
