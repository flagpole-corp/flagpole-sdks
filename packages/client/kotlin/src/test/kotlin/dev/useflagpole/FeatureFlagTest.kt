package dev.useflagpole

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class FeatureFlagTest {
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

    @Test
    fun `decodes a full payload`() {
        val body =
            """
            {
              "_id": "abc123",
              "name": "promo-2026",
              "description": "spring promo",
              "isEnabled": true,
              "project": "web",
              "organization": "acme",
              "environments": ["production", "staging"],
              "conditions": { "rollout": { "percentage": 25 } },
              "createdAt": "2026-03-01T12:00:00Z",
              "__v": 3
            }
            """.trimIndent()
        val flag = json.decodeFromString(FeatureFlag.serializer(), body)

        assertEquals("abc123", flag.id)
        assertEquals("promo-2026", flag.name)
        assertTrue(flag.isEnabled)
        assertEquals(listOf("production", "staging"), flag.environments)
        assertEquals("2026-03-01T12:00:00Z", flag.createdAt)

        val percentage =
            flag.conditions["rollout"]!!.jsonObject["percentage"]!!.jsonPrimitive.int
        assertEquals(25, percentage)
    }

    @Test
    fun `tolerates missing fields`() {
        val flag = json.decodeFromString(FeatureFlag.serializer(), """{ "name": "minimal" }""")

        assertEquals("minimal", flag.name)
        assertEquals("", flag.id)
        assertEquals(false, flag.isEnabled)
        assertTrue(flag.environments.isEmpty())
        assertNull(flag.createdAt)
    }

    @Test
    fun `decodes an array`() {
        val body =
            """[{ "_id": "1", "name": "a", "isEnabled": true }, { "_id": "2", "name": "b" }]"""
        val flags =
            json.decodeFromString(ListSerializer(FeatureFlag.serializer()), body)
        assertEquals(listOf("a", "b"), flags.map { it.name })
    }
}
