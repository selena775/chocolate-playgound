package com.example.chocolate.data

import com.apollographql.apollo.ApolloClient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class LiveBffTest {
  @Test
  fun generatedApolloQueryReachesBffAndRestBackend() = runTest {
    val url = System.getenv("PLAYGROUND_GRAPHQL_URL")
    assumeTrue("Set PLAYGROUND_GRAPHQL_URL to enable the live backend test.", url != null)
    val client = ApolloClient.Builder().serverUrl(requireNotNull(url)).build()
    try {
      val chocolates = ApolloChocolateRepository(client).getChocolates()
      assertEquals(3, chocolates.size)
      assertEquals(Chocolate(
        "dark-70",
        "Dark chocolate",
        "Rich dark chocolate with a smooth finish.",
        70,
        450,
        "AUD",
      ), chocolates.first())
    } finally {
      client.close()
    }
  }
}
