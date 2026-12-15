package com.example.chocolate

import android.app.Application
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.okHttpClient
import com.example.chocolate.data.ApolloChocolateRepository
import com.example.chocolate.data.ChocolateRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class ChocolateApplication : Application() {
  val repository: ChocolateRepository by lazy {
    ApolloChocolateRepository(
      ApolloClient.Builder()
        .serverUrl(BuildConfig.GRAPHQL_URL)
        .okHttpClient(
          OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
        )
        .build()
    )
  }
}
