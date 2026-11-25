package com.example.momentrip.model

import com.google.gson.annotations.SerializedName

// TourAPI 원본 응답 구조 매핑
data class TourApiResponse(
    @SerializedName("response") val response: ResponseData? = null
)

data class ResponseData(
    @SerializedName("header") val header: HeaderData? = null,
    @SerializedName("body") val body: BodyData? = null
)

data class HeaderData(
    @SerializedName("resultCode") val resultCode: String? = null,
    @SerializedName("resultMsg") val resultMsg: String? = null
)

data class BodyData(
    @SerializedName("items") val items: ItemWrapper? = null,
    @SerializedName("numOfRows") val numOfRows: Int? = 0,
    @SerializedName("pageNo") val pageNo: Int? = 0,
    @SerializedName("totalCount") val totalCount: Int? = 0
)

data class ItemWrapper(
    @SerializedName("item") val itemList: List<PlaceItem>? = emptyList()
)

// 앱에서 실제로 사용할 장소 아이템
data class PlaceItem(
    @SerializedName("contentid") val contentId: String? ="", // 고유 아이디
    @SerializedName("contenttypeid") val contentTypeId: String? ="", //종 류
    @SerializedName("title") val title: String? ="", // 이름
    @SerializedName("addr1") val address: String? ="", // 주소
    @SerializedName("firstimage") val imageUrl: String?=null, // 썸네일
    @SerializedName("mapx") val mapX: String?=null, // 경도
    @SerializedName("mapy") val mapY: String?=null // 위도
)