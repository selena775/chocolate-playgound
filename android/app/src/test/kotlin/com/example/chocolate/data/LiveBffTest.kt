package com.example.chocolate.data

import com.apollographql.apollo.ApolloClient
import com.example.chocolate.createApolloClient
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class LiveBffTest {
  @Test
  fun subscriptionReceivesInitialCatalogueAndMutationUpdate() = runBlocking {
    val url = System.getenv("PLAYGROUND_GRAPHQL_URL")
    assumeTrue("Set PLAYGROUND_GRAPHQL_URL to enable the live backend test.", url != null)
    val endpoint = requireNotNull(url)
    val client = createApolloClient(endpoint)
    try {
      val repository = ApolloChocolateRepository(client)
      val updates = Channel<List<Chocolate>>(Channel.UNLIMITED)
      val job = launch { repository.observeChocolates().collect { updates.send(it) } }
      try {
        withTimeout(15_000) {
          val initial = updates.receive()
          val created = repository.createChocolate(NewChocolate("Live test", "Subscription test", 60, 500, "AUD"))
          val next = updates.receive()
          assertEquals(initial.size + 1, next.size)
          assertEquals(created, next.first { it.id == created.id })
        }
      } finally {
        job.cancel()
        updates.close()
      }
    } finally {
      client.close()
    }
  }

  @Test
  fun generatedApolloQueryReachesBffAndRestBackend() = runTest {
    val url = System.getenv("PLAYGROUND_GRAPHQL_URL")
    assumeTrue("Set PLAYGROUND_GRAPHQL_URL to enable the live backend test.", url != null)
    val client = ApolloClient.Builder().serverUrl(requireNotNull(url)).build()
    try {
      val repository = ApolloChocolateRepository(client)
      val chocolates = repository.getChocolates()
      assertTrue(chocolates.size >= 3)
      assertEquals(Chocolate(
        "dark-70",
        "Dark chocolate",
        "Rich dark chocolate with a smooth finish.",
        70,
        450,
        "AUD",
      ), chocolates.first())
      assertEquals(chocolates.first(), repository.getChocolateById(chocolates.first().id))
      assertEquals(null, repository.getChocolateById("missing"))
    } finally {
      client.close()
    }
  }
}
