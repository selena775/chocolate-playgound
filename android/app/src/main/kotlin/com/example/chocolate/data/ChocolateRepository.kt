package com.example.chocolate.data

import com.apollographql.apollo.ApolloClient
import com.example.chocolate.graphql.GetChocolatesQuery
import java.io.IOException

data class Chocolate(
  val id: String,
  val name: String,
  val description: String,
  val cocoaPercentage: Int,
  val priceInCents: Int,
  val currency: String,
)

fun interface ChocolateRepository {
  suspend fun getChocolates(): List<Chocolate>
}

class CatalogException(message: String, cause: Throwable? = null) : IOException(message, cause)

class ApolloChocolateRepository(private val apolloClient: ApolloClient) : ChocolateRepository {
  override suspend fun getChocolates(): List<Chocolate> {
    val response = apolloClient.query(GetChocolatesQuery()).execute()
    response.exception?.let { throw CatalogException("Unable to connect to the GraphQL BFF.", it) }
    val errors = response.errors
    if (!errors.isNullOrEmpty()) {
      throw CatalogException(errors.joinToString("; ") { it.message })
    }
    val data = response.data ?: throw CatalogException("The GraphQL BFF returned no data.")
    return data.chocolates.map {
      Chocolate(it.id, it.name, it.description, it.cocoaPercentage, it.priceInCents, it.currency)
    }
  }
}
