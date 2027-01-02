package com.kingmang.ixion.matching

import com.kingmang.ixion.types.Type
import java.io.*
import java.util.Base64

/** Shared, effect-free decision plan consumed by ASM and Java code generation. */
sealed interface PatternTest {
    /** Accepts any subject without inspecting its contents. */
    data object AnyValue : PatternTest

    /** Compares the subject with the encoded literal of the specified kind. */
    data class Literal(val kind: String, val text: String) : PatternTest

    /** Checks a product's identity and applies nested tests to its fields. */
    data class Product(val kind: String, val tag: Int, val variant: String, val fields: List<PatternTest>) : PatternTest

    /** Tests a list prefix and optionally matches the remaining suffix. */
    data class Sequence(val elements: List<PatternTest>, val rest: PatternTest?) : PatternTest

    /** Checks the subject against an entry in the plan's runtime tag table. */
    data class TypeTag(val index: Int) : PatternTest
}

/** Describes a branch variable and the path to its value within the subject. */
data class PatternBinding(val name: String, val type: Type, val path: String)

/** Combines the runtime test, tag table and extraction paths with the static coverage pattern. */
data class PatternPlan(
    val test: PatternTest,
    val tags: List<Type>,
    val bindings: List<PatternBinding>,
    val coverage: CoverPattern
) {
    /** Serialized test computed once when code generation first needs it. */
    val encoded: String by lazy {
        PatternCodec.encode(test)
    }
}

/** One distinguishable case in a domain, with a diagnostic label and ordered field types. */
data class CoverConstructor(val key: String, val label: String, val fields: List<Type>)

/** Pattern matrix entry whose absent constructor denotes a wildcard. */
data class CoverPattern(val constructor: CoverConstructor? = null, val fields: List<CoverPattern> = emptyList())

/** Serializes decision trees as Base64 strings for embedding in generated code. */
object PatternCodec {
    /** Writes a recursive test tree into a Base64 constant. */
    fun encode(test: PatternTest): String {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use {
            write(it, test)
        }
        return Base64.getEncoder().encodeToString(buffer.toByteArray())
    }

    /** Restores a decision tree from a constant produced by [encode]. */
    fun decode(value: String): PatternTest =
        DataInputStream(ByteArrayInputStream(Base64.getDecoder().decode(value))).use(::read)

    /** Writes a UTF-8 string prefixed by its byte length. */
    private fun text(out: DataOutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    /** Reads a length-prefixed UTF-8 string. */
    private fun text(input: DataInputStream): String {
        val bytes = ByteArray(input.readInt())
        input.readFully(bytes)
        return bytes.toString(Charsets.UTF_8)
    }

    /** Writes the node discriminator followed by its data and child tests. */
    private fun write(out: DataOutputStream, test: PatternTest) {
        when (test) {
            PatternTest.AnyValue -> out.writeByte(0)
            is PatternTest.Literal -> {
                out.writeByte(1)
                text(out, test.kind)
                text(out, test.text)
            }

            is PatternTest.Product -> {
                out.writeByte(2)
                text(out, test.kind)
                out.writeInt(test.tag)
                text(out, test.variant)
                out.writeInt(test.fields.size)
                test.fields.forEach {
                    write(out, it)
                }
            }

            is PatternTest.Sequence -> {
                out.writeByte(3)
                out.writeInt(test.elements.size)
                test.elements.forEach {
                    write(out, it)
                }
                out.writeBoolean(test.rest != null)
                test.rest?.let {
                    write(out, it)
                }
            }

            is PatternTest.TypeTag -> {
                out.writeByte(4)
                out.writeInt(test.index)
            }
        }
    }

    /** Reads a discriminator and reconstructs the corresponding test and children. */
    private fun read(input: DataInputStream): PatternTest = when (input.readUnsignedByte()) {
        0 -> PatternTest.AnyValue
        1 -> PatternTest.Literal(text(input), text(input))
        2 -> {
            val kind = text(input)
            val tag = input.readInt()
            val variant = text(input)
            PatternTest.Product(kind, tag, variant, List(input.readInt()) {
                read(input)
            })
        }

        3 -> {
            val elements = List(input.readInt()) {
                read(input)
            }
            PatternTest.Sequence(
                elements,
                if (input.readBoolean()) read(input) else null
            )
        }

        4 -> PatternTest.TypeTag(input.readInt())
        else -> error("Invalid compiler pattern plan")
    }
}
