package com.example.chocolate.data

import com.apollographql.apollo.ApolloClient
import com.example.chocolate.graphql.CreateChocolateMutation
import com.example.chocolate.graphql.GetChocolateByIdQuery
import com.example.chocolate.graphql.GetChocolatesQuery
import com.example.chocolate.graphql.ObserveChocolatesSubscription
import com.example.chocolate.graphql.type.CreateChocolateInput
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Chocolate(
  val id: String,
  val name: String,
  val description: String,
  val cocoaPercentage: Int,
  val priceInCents: Int,
  val currency: String,
)

data class NewChocolate(
  val name: String,
  val description: String,
  val cocoaPercentage: Int,
  val priceInCents: Int,
  val currency: String,
)

interface ChocolateRepository {
  suspend fun getChocolates(): List<Chocolate>
  fun observeChocolates(): Flow<List<Chocolate>>
  suspend fun getChocolateById(id: String): Chocolate?
  suspend fun createChocolate(chocolate: NewChocolate): Chocolate
}

class CatalogException(message: String, cause: Throwable? = null) : IOException(message, cause)

class ApolloChocolateRepository(private val apolloClient: ApolloClient) : ChocolateRepository {
  override fun observeChocolates(): Flow<List<Chocolate>> =
    apolloClient.subscription(ObserveChocolatesSubscription()).toFlow().map { response ->
      response.exception?.let { throw CatalogException("Unable to connect to the GraphQL BFF.", it) }
      val errors = response.errors
      if (!errors.isNullOrEmpty()) {
        throw CatalogException(errors.joinToString("; ") { it.message })
      }
      val data = response.data ?: throw CatalogException("The GraphQL BFF returned no data.")
      data.chocolatesChanged.map {
        Chocolate(it.id, it.name, it.description, it.cocoaPercentage, it.priceInCents, it.currency)
      }
    }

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

  override suspend fun getChocolateById(id: String): Chocolate? {
    val response = apolloClient.query(GetChocolateByIdQuery(id)).execute()
    response.exception?.let { throw CatalogException("Unable to connect to the GraphQL BFF.", it) }
    val errors = response.errors
    if (!errors.isNullOrEmpty()) {
      throw CatalogException(errors.joinToString("; ") { it.message })
    }
    val data = response.data ?: throw CatalogException("The GraphQL BFF returned no data.")
    return data.chocolateById?.let {
      Chocolate(it.id, it.name, it.description, it.cocoaPercentage, it.priceInCents, it.currency)
    }
  }

  override suspend fun createChocolate(chocolate: NewChocolate): Chocolate {
    val input = CreateChocolateInput(
      name = chocolate.name,
      description = chocolate.description,
      cocoaPercentage = chocolate.cocoaPercentage,
      priceInCents = chocolate.priceInCents,
      currency = chocolate.currency,
    )
    val response = apolloClient.mutation(CreateChocolateMutation(input)).execute()
    response.exception?.let { throw CatalogException("Unable to connect to the GraphQL BFF.", it) }
    val errors = response.errors
    if (!errors.isNullOrEmpty()) {
      throw CatalogException(errors.joinToString("; ") { it.message })
    }
    val data = response.data ?: throw CatalogException("The GraphQL BFF returned no data.")
    val created = data.createChocolate
    return Chocolate(created.id, created.name, created.description, created.cocoaPercentage, created.priceInCents, created.currency)
  }
}
