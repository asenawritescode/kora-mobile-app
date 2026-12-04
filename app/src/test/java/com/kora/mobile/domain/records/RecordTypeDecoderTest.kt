package com.kora.mobile.domain.records

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Schemas are the Engine's real answers from `src/test/resources/records/` (ticket R0). */
@RunWith(RobolectricTestRunner::class)
class RecordTypeDecoderTest {
    private fun text(path: String) =
        javaClass.classLoader!!.getResourceAsStream(path)!!.use { it.readBytes().toString(Charsets.UTF_8) }

    private fun fixture(path: String): RecordType = RecordTypeDecoder.decode(JSONObject(text("records/$path")))

    /** A minimal envelope; [doctypeExtra] is merged into the doctype object. */
    private fun envelope(
        doctypeExtra: String = "",
        permissions: String? = null,
        fields: String = "[]",
    ): JSONObject {
        val extra = if (doctypeExtra.isBlank()) "" else ",$doctypeExtra"
        val perms = permissions?.let { ",\"permissions\":$it" }.orEmpty()
        return JSONObject("""{"data":{"doctype":{"name":"Thing","fields":$fields$extra}$perms}}""")
    }

    @Test
    fun bothRealSchemasDecodeAsGenericTypesWithFields() {
        val a = fixture("a/schema.json")
        val b = fixture("b/schema.json")
        for (type in listOf(a, b)) {
            assertTrue(type.fields.isNotEmpty())
            assertTrue(type.fields.all { it.fieldname.isNotBlank() })
            assertEquals(RecordAccess.Generic, type.access)
            assertEquals(Permissions(create = true, write = true, delete = true), type.permissions)
        }
        val typesA = a.fields.map { it.fieldtype }.toSet()
        val typesB = b.fields.map { it.fieldtype }.toSet()
        assertTrue(typesA != typesB)
        assertTrue(typesB.contains("Table"))
    }

    @Test
    fun permissionsComeFromTheBlockOrDefaultToNothing() {
        val cases =
            listOf(
                Triple("all true", """{"create":true,"write":true,"delete":true}""", Permissions(true, true, true)),
                Triple("create only", """{"create":true}""", Permissions(create = true)),
                Triple("missing block", null, Permissions()),
            )
        for ((case, input, expected) in cases) {
            val decoded = RecordTypeDecoder.decode(envelope(permissions = input))
            assertEquals(case, expected, decoded.permissions)
        }
    }

    @Test
    fun accessFollowsStudioOwnershipRule() {
        val owner = "\"module_owner_id\":\"sales\""
        val cases =
            listOf(
                Triple("no owner", "", RecordAccess.Generic),
                Triple(
                    "owned, published, default mode",
                    "$owner,\"module_access\":\"published\"",
                    RecordAccess.Generic,
                ),
                Triple(
                    "owned, published, crud mode",
                    "$owner,\"module_access\":\"published\",\"module_ownership_mode\":\"crud\"",
                    RecordAccess.Generic,
                ),
                Triple(
                    "owned, published, commands only",
                    "$owner,\"module_access\":\"published\",\"module_ownership_mode\":\"commands_only\"",
                    RecordAccess.OwnerControlled("sales"),
                ),
                Triple("owned, private", "$owner,\"module_access\":\"private\"", RecordAccess.OwnerControlled("sales")),
                Triple("owned, no access key", owner, RecordAccess.OwnerControlled("sales")),
            )
        for ((case, extra, expected) in cases) {
            val decoded = RecordTypeDecoder.decode(envelope(doctypeExtra = extra))
            assertEquals(case, expected, decoded.access)
        }
    }

    @Test
    fun fieldKeepsConstraintsDependsOnLinkedFieldAndAccept() {
        val fields =
            """[{"fieldname":"amount","fieldtype":"Currency","label":"Amount","reqd":true,
                "depends_on":"eval:doc.kind","linked_field":"product.selling_price","accept":"image/*",
                "constraints":[{"type":"min","value":0,"message":"Too small"},
                  {"type":"one_of","values":["a","b"],"pattern":"^x","condition":"doc.kind"}]}]"""
        val field = RecordTypeDecoder.decode(envelope(fields = fields)).fields.single()
        assertEquals("amount", field.fieldname)
        assertEquals("Currency", field.fieldtype)
        assertTrue(field.reqd)
        assertEquals("eval:doc.kind", field.dependsOn)
        assertEquals("product.selling_price", field.linkedField)
        assertEquals("image/*", field.accept)
        assertEquals(2, field.constraints.size)
        assertEquals("0", field.constraints[0].value)
        assertEquals("Too small", field.constraints[0].message)
        assertEquals(listOf("a", "b"), field.constraints[1].values)
        assertEquals("^x", field.constraints[1].pattern)
        assertEquals("doc.kind", field.constraints[1].condition)
    }

    @Test
    fun missingKeysTakeSafeDefaults() {
        val type = RecordTypeDecoder.decode(JSONObject("""{"data":{"doctype":{}}}"""))
        assertEquals("", type.name)
        assertEquals("", type.resourceName)
        assertEquals("name", type.titleField)
        assertEquals("modified", type.sortField)
        assertEquals("DESC", type.sortOrder)
        assertEquals(emptyList<String>(), type.searchFields)
        assertFalse(type.isChildTable)
        assertFalse(type.isSubmittable)
        assertTrue(type.fields.isEmpty())
        assertEquals(Permissions(), type.permissions)
        assertEquals(RecordAccess.Generic, type.access)
    }

    @Test
    fun searchFieldsSplitOnCommasAndBlankFieldnameBecomesLayoutRow() {
        val decoded =
            RecordTypeDecoder.decode(
                envelope(
                    doctypeExtra = "\"search_fields\":\" a, b ,,c \"",
                    fields = """[{"fieldname":"","fieldtype":"Section Break"}]""",
                ),
            )
        assertEquals(listOf("a", "b", "c"), decoded.searchFields)
        assertEquals("_layout_0", decoded.fields.single().fieldname)
    }
}
