package id.fibonacci.day1radar

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface GitHubRadarApi {
    @GET("fibonacci-id/RadarApk/main/data/latest_items.json")
    suspend fun getLatestItems(
        @Query("t") timestamp: Long = System.currentTimeMillis()
    ): RadarDatabase
}

object GitHubRadarClient {
    private const val BASE_URL = "https://raw.githubusercontent.com/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val api: GitHubRadarApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GitHubRadarApi::class.java)
    }
}