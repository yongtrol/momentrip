package com.example.momentrip.network

import com.example.momentrip.model.TourApiResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface TourApiService {

    // 1) 키워드 검색 + 타입(취향) 필터링
    @GET("searchKeyword2")
    suspend fun searchPlaces(
        @Query("serviceKey") serviceKey: String,
        @Query("keyword") keyword: String,                     // 검색어 (예: "강릉")
        @Query("contentTypeId") contentTypeId: String? = null, // 필터: 취향 매핑 코드 (12, 14, 15, 28, 39)
        @Query("arrange") arrange: String = "P",               // 필터 : 불러오는 순서 지정 "P" 조회순/인기순
        @Query("areaCode") areaCode: String? = null,           // 필터: 지역 코드 (서울=1, 강원=32 등)
        @Query("lclsSystm1") lclsSystm1: String? = null,        // 필터: 신분류 대분류 (NA=자연관광, HS=역사관광)
        @Query("numOfRows") numOfRows: Int = 20,
        @Query("pageNo") pageNo: Int = 1,
        @Query("MobileOS") mobileOS: String = "AND",
        @Query("MobileApp") mobileApp: String = "Momentrip",
        @Query("_type") type: String = "json"
    ): Response<TourApiResponse>

    // 2) 지역/취향 기반 목록 조회 (검색어가 없을 때 취향별 데이터 추천용)
    @GET("areaBasedList2")
    suspend fun getAreaBasedPlaces(
        @Query("serviceKey") serviceKey: String,
        @Query("contentTypeId") contentTypeId: String? = null,
        @Query("areaCode") areaCode: String? = null,
        @Query("lclsSystm1") lclsSystm1: String? = null,        // 필터: 신분류 대분류 (NA=자연관광, HS=역사관광)
        @Query("numOfRows") numOfRows: Int = 20,
        @Query("pageNo") pageNo: Int = 1,
        @Query("MobileOS") mobileOS: String = "AND",
        @Query("MobileApp") mobileApp: String = "Momentrip",
        @Query("_type") type: String = "json"
    ): Response<TourApiResponse>
}