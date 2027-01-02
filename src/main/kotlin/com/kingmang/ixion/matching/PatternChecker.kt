package com.kingmang.ixion.matching

import com.kingmang.ixion.ast.*
import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.typechecker.*
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.TupleType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter
import com.kingmang.ixion.types.UnionType

/** Validates a pattern against its subject and builds runtime tests and coverage information together. */
class PatternChecker(
    private val resolve: (TypeStatement) -> Type,
    private val lookup: (String) -> Type?,
    private val fail: (Pattern, String) -> Nothing
) {
    /** Types referenced by indexed runtime tests. */
    private val tags = arrayListOf<Type>()

    /** Variables to extract after a successful match. */
    private val bindings = arrayListOf<PatternBinding>()

    /** Names already bound within the pattern. */
    private val names = hashSetOf<String>()

    /** Builds the decision plan for [pattern] given a subject of type [expected]. */
    fun check(pattern: Pattern, expected: Type): PatternPlan {
        val (test, cover) = compile(pattern, expected, "")
        return PatternPlan(test, tags.toList(), bindings.toList(), cover)
    }

    /** Records an extraction path and rejects repeated binding names. */
    private fun bind(pattern: Pattern, name: String, type: Type, path: String) {
        if (!names.add(name)) {
            fail(pattern, "pattern.duplicate_binding: $name")
        }
        bindings.add(PatternBinding(name, type, path))
    }

    /** Returns the index of a type in the plan's tag table. */
    private fun tag(type: Type): Int {
        tags.add(type)
        return tags.lastIndex
    }

    /** Appends one extraction step to the path from the subject. */
    private fun path(base: String, part: String) = if (base.isEmpty()) part else "$base.$part"

    /** Returns a diagnostic name for a named or structural type. */
    private fun named(node: TypeStatement): String = node.identifier?.source ?: "<structural type>"

    /** Resolves a pattern's owner using the expected subject type. */
    private fun owner(pattern: Pattern, node: TypeStatement, expected: Type): Type {
        if (node.form != TypeForm.NAME) {
            fail(pattern, "pattern.expected_nominal_type")
        }
        val raw = lookup(named(node)) ?: fail(pattern, "pattern.unknown_type: ${named(node)}")
        if (node.arguments.isNotEmpty()) {
            return resolve(node)
        }
        return when {
            raw is AdtType && expected is AdtType && raw.declaration.id == expected.declaration.id -> expected
            raw is StructType && expected is AppliedStructType && raw.declarationId == expected.declarationId -> expected
            raw is AdtType && raw.declaration.parameters.isNotEmpty() -> fail(
                pattern,
                "pattern.type_arguments_required: ${raw.name}"
            )

            else -> raw
        }
    }

    /** Checks for type parameters that still require specialization. */
    private fun generic(type: Type): Boolean = when (type) {
        is TypeParameter -> true
        is AdtType -> type.arguments.any(::generic)
        is AppliedStructType -> type.arguments.any(::generic)
        is ListType -> generic(type.element)
        is TupleType -> type.elements.any(::generic)
        is LambdaType -> type.parameters.any {
            generic(it.second)
        } || generic(type.returnType)
        else -> false
    }

    /** Checks whether the two types can describe a common value. */
    private fun overlap(a: Type, b: Type): Boolean = when {
        a is TypeParameter || b is TypeParameter -> true
        a is AdtType && b is AdtType -> a.declaration.id == b.declaration.id && (generic(a) || generic(b))
        a is StructType && b is StructType -> a.declarationId == b.declarationId && (generic(a) || generic(b))
        a is ListType && b is ListType -> generic(a) || generic(b)
        a is TupleType && b is TupleType -> a.elements.size == b.elements.size && (generic(a) || generic(b))
        a is LambdaType && b is LambdaType -> a.parameters.size == b.parameters.size && (generic(a) || generic(b))
        else -> false
    }

    /** Recursively builds the executable test and its coverage pattern at the same path. */
    private fun compile(pattern: Pattern, expected: Type, at: String): Pair<PatternTest, CoverPattern> {
        if (expected is UnionType && pattern !is WildcardPattern && pattern !is BindingPattern) {
            val alternatives = expected.alternatives.toList()
            if (alternatives.indices.any { i ->
                alternatives.drop(i + 1).any {
                    overlap(alternatives[i], it)
                }
            }) {
                fail(pattern, "pattern.overlapping_generic_union: use named ADT variants or a covering binding")
            }
        }
        if (expected is UnionType && pattern !is WildcardPattern && pattern !is BindingPattern && pattern !is TypePattern) {
            val candidates = expected.alternatives.filter { type ->
                when (pattern) {
                    is ConstructorPattern -> type is AdtType && (lookup(named(pattern.owner)) as? AdtType)?.declaration?.id == type.declaration.id &&
                            (pattern.owner.arguments.isEmpty() || resolve(pattern.owner).identity == type.identity)

                    is StructPattern -> type is StructType && (lookup(named(pattern.type)) as? StructType)?.declarationId == type.declarationId &&
                            (pattern.type.arguments.isEmpty() || resolve(pattern.type).identity == type.identity)

                    is TuplePattern -> type is TupleType && type.elements.size == pattern.elements.size
                    is ListPattern -> type is ListType
                    is LiteralPattern -> type.identity == literalType(pattern).identity
                    else -> false
                }
            }
            val type = candidates.singleOrNull() ?: fail(pattern, "pattern.ambiguous_union_alternative")
            val nested = compile(pattern, type, at)
            return nested.first to CoverPattern(unionConstructor(type), listOf(nested.second))
        }
        return when (pattern) {
            is WildcardPattern -> PatternTest.AnyValue to CoverPattern()
            is BindingPattern -> {
                bind(pattern, pattern.name.source, expected, at)
                PatternTest.AnyValue to CoverPattern()
            }

            is TypePattern -> {
                val target = resolve(pattern.type)
                if (expected !== PrimitiveType.ANY && (if (expected is UnionType) expected.alternatives.none {
                    it.identity == target.identity
                } else expected.identity != target.identity)) {
                        fail(
                        pattern,
                        "pattern.impossible_type: ${target.name}"
                )
                    }
                bind(pattern, pattern.binding.source, target, at)
                (if (expected !is UnionType && expected !== PrimitiveType.ANY || target === PrimitiveType.ANY) PatternTest.AnyValue else PatternTest.TypeTag(
                    tag(target)
                )) to if (expected is UnionType) CoverPattern(
                    unionConstructor(target),
                    listOf(CoverPattern())
                ) else if (expected === PrimitiveType.ANY && target !== PrimitiveType.ANY) CoverPattern(
                    unionConstructor(
                        target
                    ), listOf(CoverPattern())
                ) else CoverPattern()
            }

            is LiteralPattern -> {
                val type = literalType(pattern)
                if (expected !== PrimitiveType.ANY && type.identity != expected.identity) {
                    fail(
                        pattern,
                        "pattern.literal_type_mismatch"
                    )
                }
                val kind = TypeTags.constant(type)
                val source = (pattern.value as? LiteralExpression)?.literal?.source ?: "()"
                val text = when (type) {
                    PrimitiveType.INT -> source.toInt().toString()
                    PrimitiveType.FLOAT -> source.toFloat()
                        .let {
                            if (it == 0.0f) {
                                "0.0"
                            } else {
                                it.toString()
                            }
                        }
                    PrimitiveType.DOUBLE -> source.toDouble()
                        .let {
                            if (it == 0.0) {
                                "0.0"
                            } else {
                                it.toString()
                            }
                        }
                    else -> source
                }
                val constructor = CoverConstructor("literal:$kind:$text", text, emptyList())
                PatternTest.Literal(kind, text) to CoverPattern(constructor)
            }

            is ConstructorPattern -> {
                val type = owner(pattern, pattern.owner, expected) as? AdtType ?: fail(pattern, "pattern.expected_adt")
                if (expected !== PrimitiveType.ANY && type.identity != expected.identity) {
                    fail(
                        pattern,
                        "pattern.wrong_adt: ${type.name}"
                    )
                }
                val variant = type.declaration.variants.find {
                    it.name == pattern.variant.source
                }
                    ?: fail(pattern, "pattern.unknown_variant: ${pattern.variant.source}")
                val fields = type.fields(variant)
                if (fields.size != pattern.fields.size) {
                    fail(
                        pattern,
                        "pattern.arity: ${variant.name} expects ${fields.size} fields"
                    )
                }
                val children = fields.indices.map {
                    compile(pattern.fields[it], fields[it].second, path(at, "f$it"))
                }
                PatternTest.Product("adt", tag(type), variant.name, children.map {
                    it.first
                }) to
                        CoverPattern(adtConstructor(type, variant), children.map {
                            it.second
                        })
            }

            is StructPattern -> {
                val type =
                    owner(pattern, pattern.type, expected) as? StructType ?: fail(pattern, "pattern.expected_struct")
                if (expected !== PrimitiveType.ANY && type.identity != expected.identity) {
                    fail(
                        pattern,
                        "pattern.wrong_struct"
                    )
                }
                val supplied = pattern.fields.map {
                    it.first.source
                }
                if (supplied.distinct().size != supplied.size) {
                    fail(pattern, "pattern.duplicate_field")
                }
                if (supplied.any { name ->
                    type.parameters.none {
                        it.first == name
                    }
                }) {
                    fail(
                        pattern,
                        "pattern.unknown_field"
                    )
                }
                val children = type.parameters.mapIndexed { index, field ->
                    val child = pattern.fields.find {
                        it.first.source == field.first
                    }?.second
                    if (child == null) {
                        PatternTest.AnyValue to CoverPattern()
                    } else {
                        compile(
                            child,
                            field.second,
                            path(at, "f$index")
                        )
                    }
                }
                PatternTest.Product("struct", tag(type), "", children.map {
                    it.first
                }) to
                        CoverPattern(productConstructor(type), children.map {
                            it.second
                        })
            }

            is TuplePattern -> {
                val type = expected as? TupleType ?: fail(pattern, "pattern.expected_tuple")
                if (type.elements.size != pattern.elements.size) {
                    fail(pattern, "pattern.tuple_arity")
                }
                val children =
                    type.elements.indices.map {
                        compile(pattern.elements[it], type.elements[it], path(at, "f$it"))
                    }
                PatternTest.Product("tuple", tag(type), "", children.map {
                    it.first
                }) to
                        CoverPattern(productConstructor(type), children.map {
                            it.second
                        })
            }

            is ListPattern -> {
                val type = expected as? ListType ?: fail(pattern, "pattern.expected_list")
                val children = pattern.elements.mapIndexed { index, child ->
                    compile(
                        child,
                        type.element,
                        path(at, "i$index")
                    )
                }
                val rest = pattern.rest?.let {
                    compile(it, type, path(at, "r${children.size}"))
                }
                var cover = rest?.second ?: CoverPattern(nilConstructor())
                for (child in children.asReversed()) {
                    cover =
                        CoverPattern(consConstructor(type), listOf(child.second, cover))
                }
                PatternTest.Sequence(children.map {
                    it.first
                }, rest?.first) to cover
            }
        }
    }

    /** Determines the type used to compare a pattern literal. */
    private fun literalType(pattern: LiteralPattern): Type {
        val value = pattern.value
        if (value is UnitExpression) {
            return PrimitiveType.UNIT
        }
        val literal = value as LiteralExpression
        return Literals.typeOf(literal.literal.type)
    }

    companion object {
        /** Describes one alternative of a union for coverage analysis. */
        fun unionConstructor(type: Type) =
            CoverConstructor("type:${TypeTags.constant(type)}", TypeTags.constant(type), listOf(type))

        /** Describes a variant and its specialized payload for coverage analysis. */
        fun adtConstructor(type: AdtType, variant: AdtVariant) = CoverConstructor(
            "variant:${variant.name}",
            "${type.declaration.id.name}::${variant.name}",
            type.fields(variant).map {
                it.second
            })

        /** Describes the fields of a tuple or structure as a single constructor. */
        fun productConstructor(type: Type) = CoverConstructor(
            "product:${TypeTags.constant(type)}", type.name, when (type) {
                is TupleType -> type.elements
                is StructType -> type.parameters.map {
                    it.second
                }
                else -> emptyList()
            }
        )

        /** Represents the empty list in the coverage matrix. */
        fun nilConstructor() = CoverConstructor("nil", "[]", emptyList())

        /** Decomposes a nonempty list into its head and remaining list. */
        fun consConstructor(type: ListType) = CoverConstructor("cons", "[_, .._]", listOf(type.element, type))

        /** Checks whether a recursive type admits a finite value. */
        private fun inhabitable(
            type: Type,
            active: Set<Type> = emptySet(),
            depth: Int = 0
        ): Boolean {
            if (type === PrimitiveType.NEVER) {
                return false
            }
            if (depth > 64) {
                return true
            } // Unknown is conservative: never omit a possibly inhabited constructor.
            val key = type.identity
            if (key in active) {
                return false
            }
            val next = active + key
            return when (type) {
                is AdtType -> type.declaration.variants.any { variant ->
                    type.fields(variant).all {
                        inhabitable(it.second, next, depth + 1)
                    }
                }

                is StructType -> type.parameters.all {
                    inhabitable(it.second, next, depth + 1)
                }
                is TupleType -> type.elements.all {
                    inhabitable(it, next, depth + 1)
                }
                is UnionType -> type.alternatives.any {
                    inhabitable(it, next, depth + 1)
                }
                else -> true // Lists have [], functions can diverge, and type parameters are unconstrained.
            }
        }

        /** Enumerates constructors for a closed domain, returning null for open domains. */
        fun universe(type: Type): List<CoverConstructor>? = when (type) {
            is UnionType -> type.alternatives.filter {
                inhabitable(it)
            }.map(::unionConstructor)
            is AdtType -> type.declaration.variants.filter { variant ->
                type.fields(variant).all {
                    inhabitable(it.second)
                }
            }.map {
                adtConstructor(type, it)
            }

            is TupleType, is StructType -> if (inhabitable(type)) listOf(productConstructor(type)) else emptyList()
            is ListType -> listOf(nilConstructor(), consConstructor(type))
            PrimitiveType.BOOLEAN -> listOf(
                CoverConstructor("literal:bool:true", "true", emptyList()),
                CoverConstructor("literal:bool:false", "false", emptyList())
            )

            PrimitiveType.UNIT -> listOf(CoverConstructor("literal:unit:()", "()", emptyList()))
            PrimitiveType.NEVER -> emptyList()
            else -> null
        }
    }
}
