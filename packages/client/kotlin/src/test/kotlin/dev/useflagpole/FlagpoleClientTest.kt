package dev.useflagpole

import dev.useflagpole.internal.FlagTransport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

class FlagpoleClientTest {
    private val sample =
        """
        [
          { "_id": "1", "name": "new-checkout", "isEnabled": true, "environments": [] },
          { "_id": "2", "name": "legacy-banner", "isEnabled": false, "environments": [] },
          { "_id": "3", "name": "staging-only", "isEnabled": true, "environments": ["staging"] }
        ]
        """.trimIndent()

    private fun client(
        transport: FakeTransport,
        environments: List<String>? = null,
        fallbacks: Map<String, Boolean> = emptyMap(),
    ): FlagpoleClient =
        FlagpoleClient(
            apiKey = "test-key",
            config =
                FlagpoleConfig(
                    pollInterval = Duration.ZERO,
                    baseUrlOverride = "https://example.test",
                    environments = environments,
                    fallbacks = fallbacks,
                ),
            transport = transport,
        )

    @Test
    fun `start loads enabled flags`() =
        runTest {
            val c = client(FakeTransport.json(sample))
            c.start()
            assertTrue(c.isStarted.value)
            assertTrue(c.isEnabled("new-checkout"))
            assertEquals("1", c.flag("new-checkout")?.id)
            c.close()
        }

    @Test
    fun `disabled flag is false`() =
        runTest {
            val c = client(FakeTransport.json(sample))
            c.start()
            assertFalse(c.isEnabled("legacy-banner"))
            c.close()
        }

    @Test
    fun `unknown flag uses fallback`() =
        runTest {
            val c = client(FakeTransport.json(sample), fallbacks = mapOf("missing" to true))
            c.start()
            assertTrue(c.isEnabled("missing"))
            assertFalse(c.isEnabled("also-missing"))
            c.close()
        }

    @Test
    fun `environment targeting`() =
        runTest {
            val prod = client(FakeTransport.json(sample), environments = listOf("production"))
            prod.start()
            assertFalse(prod.isEnabled("staging-only"))
            assertNull(prod.flag("staging-only"))
            prod.close()

            val staging = client(FakeTransport.json(sample), environments = listOf("staging"))
            staging.start()
            assertTrue(staging.isEnabled("staging-only"))
            assertTrue(staging.isEnabled("new-checkout"))
            staging.close()
        }

    @Test
    fun `start throws on api error but client stays usable`() =
        runTest {
            val c = client(FakeTransport.json("nope", status = 401))
            val error = assertFailsWith<FlagpoleException.Api> { c.start() }
            assertEquals(401, error.statusCode)
            assertFalse(c.isEnabled("new-checkout"))
            assertTrue(c.lastError.value is FlagpoleException.Api)
            c.close()
        }

    @Test
    fun `refresh picks up changes`() =
        runTest {
            val transport = FakeTransport.json(sample)
            val c = client(transport)
            c.start()
            assertTrue(c.isEnabled("new-checkout"))

            transport.respondWith {
                FlagTransport.Response(
                    200,
                    """[{ "_id": "1", "name": "new-checkout", "isEnabled": false, "environments": [] }]""",
                )
            }
            c.refresh()
            assertFalse(c.isEnabled("new-checkout"))
            c.close()
        }

    @Test
    fun `sends api key header and environments query`() =
        runTest {
            val transport = FakeTransport.json("[]")
            val c = client(transport, environments = listOf("production", "staging"))
            c.start()

            assertEquals("test-key", transport.sentHeaders.first()["x-api-key"])
            val url = transport.requestedUrls.first()
            assertTrue(url.startsWith("https://example.test/api/feature-flags/sdk"))
            assertTrue(url.contains("environments=production,staging"))
            c.close()
        }

    @Test
    fun `featureFlagFlow emits the current value`() =
        runTest {
            val c = client(FakeTransport.json(sample))
            c.start()
            assertEquals(true, c.featureFlagFlow("new-checkout").first())
            c.close()
        }

    private val scoped =
        """
        [
          { "_id": "1", "name": "sit-only", "isEnabled": true, "environments": ["sit1"] },
          { "_id": "2", "name": "prod-only", "isEnabled": true, "environments": ["production"] }
        ]
        """.trimIndent()

    @Test
    fun `key environment replaces configured environments`() =
        runTest {
            val transport = FakeTransport.json(scoped, headers = mapOf("X-Flagpole-Environment" to "sit1"))
            val c = client(transport, environments = listOf("production"))
            c.start()

            assertEquals(listOf("sit1"), c.environments)
            assertTrue(c.isEnabled("sit-only"))
            assertFalse(c.isEnabled("prod-only"))
            c.close()
        }

    @Test
    fun `legacy key keeps configured environments`() =
        runTest {
            val transport = FakeTransport.json(scoped, headers = mapOf("x-flagpole-environment" to "*"))
            val c = client(transport, environments = listOf("production"))
            c.start()

            assertEquals(listOf("production"), c.environments)
            assertFalse(c.isEnabled("sit-only"))
            assertTrue(c.isEnabled("prod-only"))
            c.close()
        }
}
