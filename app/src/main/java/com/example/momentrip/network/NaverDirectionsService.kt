package com.example.momentrip.network

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/**
 * 네이버 클라우드 Maps - Directions 5 (자동차 경로)
 * start/goal 형식: "경도,위도"
 */
interface NaverDirectionsService {
    @GET("map-direction/v1/driving")
    suspend fun getDrivingRoute(
        @Header("x-ncp-apigw-api-key-id") clientId: String,
        @Header("x-ncp-apigw-api-key") clientSecret: String,
        @Query("start") start: String,
        @Query("goal") goal: String,
        @Query("option") option: String = "trafast" // 실시간 빠른길
    ): Response<DirectionsResponse>
}

data class DirectionsResponse(
    @SerializedName("code") val code: Int,              // 0 = 성공
    @SerializedName("message") val message: String?,
    @SerializedName("route") val route: Map<String, List<DirectionsRoute>>?
)

data class DirectionsRoute(
    // [[경도, 위도], [경도, 위도], ...] 도로를 따라가는 좌표
    @SerializedName("path") val path: List<List<Double>>?
)

object NaverDirectionsClient {
    private const val BASE_URL = "https://maps.apigw.ntruss.com/"

    val service: NaverDirectionsService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(NaverDirectionsService::class.java)
    }
}
