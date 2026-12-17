package com.example.chocolate.data

import com.apollographql.apollo.ApolloClient
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ApolloChocolateRepositoryTest {
  private lateinit var server: MockWebServer
  private lateinit var client: ApolloClient
  private lateinit var repository: ApolloChocolateRepository

  @Before
  fun setUp() {
    server = MockWebServer().apply { start() }
    client = ApolloClient.Builder().serverUrl(server.url("/graphql").toString()).build()
    repository = ApolloChocolateRepository(client)
  }

  @After
  fun tearDown() {
    client.close()
    server.close()
  }

  @Test
  fun sendsGeneratedQueryAndMapsResponse() = runTest {
    server.enqueue(MockResponse(body = """
      {"data":{"chocolates":[{"__typename":"Chocolate","id":"dark-70","name":"Dark",
      "description":"Rich","cocoaPercentage":70,"priceInCents":450,"currency":"AUD"}]}}
    """.trimIndent()))
    assertEquals(listOf(Chocolate("dark-70", "Dark", "Rich", 70, 450, "AUD")), repository.getChocolates())
    val request = server.takeRequest()
    assertEquals("POST", request.method)
    assertEquals("/graphql", request.url.encodedPath)
    assertTrue(requireNotNull(request.body).utf8().contains("GetChocolates"))
  }

  @Test
  fun sendsIdQueryAndMapsSingleChocolate() = runTest {
    server.enqueue(MockResponse(body = """
      {"data":{"chocolateById":{"__typename":"Chocolate","id":"dark-70","name":"Dark",
      "description":"Rich","cocoaPercentage":70,"priceInCents":450,"currency":"AUD"}}}
    """.trimIndent()))
    assertEquals(Chocolate("dark-70", "Dark", "Rich", 70, 450, "AUD"), repository.getChocolateById("dark-70"))
    val body = requireNotNull(server.takeRequest().body).utf8()
    assertTrue(body.contains("GetChocolateById"))
    assertTrue(body.contains("\"id\":\"dark-70\""))
  }

  @Test
  fun returnsNullForMissingChocolate() = runTest {
    server.enqueue(MockResponse(body = """{"data":{"chocolateById":null}}"""))
    assertEquals(null, repository.getChocolateById("missing"))
  }

  @Test
  fun reportsDetailGraphqlErrors() = runTest {
    server.enqueue(MockResponse(body = """
      {"data":{"chocolateById":null},"errors":[{"message":"Catalogue unavailable"}]}
    """.trimIndent()))
    try {
      repository.getChocolateById("dark-70")
      throw AssertionError("Expected a catalogue error")
    } catch (exception: CatalogException) {
      assertEquals("Catalogue unavailable", exception.message)
    }
  }

  @Test
  fun reportsGraphqlErrorsEvenWhenPartialDataExists() = runTest {
    server.enqueue(MockResponse(body = """
      {"data":{"chocolates":[]},"errors":[{"message":"Catalogue unavailable"}]}
    """.trimIndent()))
    val error = expectCatalogError()
    assertEquals("Catalogue unavailable", error.message)
  }

  @Test
  fun reportsHttpFailure() = runTest {
    server.enqueue(MockResponse(code = 503))
    assertEquals("Unable to connect to the GraphQL BFF.", expectCatalogError().message)
  }

  @Test
  fun reportsMissingData() = runTest {
    server.enqueue(MockResponse(body = """{"data":null}"""))
    assertEquals("The GraphQL BFF returned no data.", expectCatalogError().message)
  }

  @Test
  fun sendsCreateMutationAndMapsResponse() = runTest {
    server.enqueue(MockResponse(body = """
      {"data":{"createChocolate":{"__typename":"Chocolate","id":"new","name":"Dark",
      "description":"Rich","cocoaPercentage":70,"priceInCents":450,"currency":"AUD"}}}
    """.trimIndent()))
    val input = NewChocolate("Dark", "Rich", 70, 450, "AUD")
    assertEquals(Chocolate("new", "Dark", "Rich", 70, 450, "AUD"), repository.createChocolate(input))
    val request = server.takeRequest()
    assertEquals("POST", request.method)
    val body = requireNotNull(request.body).utf8()
    assertTrue(body.contains("CreateChocolate"))
    assertTrue(body.contains("\"name\":\"Dark\""))
    assertTrue(body.contains("\"cocoaPercentage\":70"))
    assertTrue(body.contains("\"priceInCents\":450"))
  }

  @Test
  fun reportsCreateMutationErrors() = runTest {
    server.enqueue(MockResponse(body = """{"data":null,"errors":[{"message":"Invalid input"}]}"""))
    try {
      repository.createChocolate(NewChocolate("Dark", "Rich", 70, 450, "AUD"))
      throw AssertionError("Expected a catalogue error")
    } catch (exception: CatalogException) {
      assertEquals("Invalid input", exception.message)
    }
  }

  private suspend fun expectCatalogError(): CatalogException {
    try {
      repository.getChocolates()
      throw AssertionError("Expected a catalogue error")
    } catch (exception: CatalogException) {
      return exception
    }
  }
}
