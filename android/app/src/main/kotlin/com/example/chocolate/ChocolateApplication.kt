package com.example.chocolate

import android.app.Application
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.okHttpClient
import com.apollographql.apollo.network.websocket.WebSocketEngine
import com.apollographql.apollo.network.websocket.WebSocketNetworkTransport
import com.example.chocolate.data.ApolloChocolateRepository
import com.example.chocolate.data.ChocolateRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class ChocolateApplication : Application() {
  val repository: ChocolateRepository by lazy {
    ApolloChocolateRepository(createApolloClient(BuildConfig.GRAPHQL_URL))
  }
}

internal fun createApolloClient(url: String): ApolloClient {
  val httpClient = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .callTimeout(15, TimeUnit.SECONDS)
    .build()
  return ApolloClient.Builder()
    .serverUrl(url)
    .okHttpClient(httpClient)
    .subscriptionNetworkTransport(
      WebSocketNetworkTransport.Builder()
        .serverUrl(url)
        .webSocketEngine(WebSocketEngine(httpClient))
        .build()
    )
    .build()
}
