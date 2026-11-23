package com.example.momentrip.model

import com.google.gson.annotations.SerializedName

// TourAPI 원본 응답 구조 매핑
data class TourApiResponse(
    @SerializedName("response") val response: ResponseData
)

data class ResponseData(
    @SerializedName("body") val body: BodyData
)

data class BodyData(
    @SerializedName("items") val items: ItemWrapper?,
    @SerializedName("totalCount") val totalCount: Int
)

data class ItemWrapper(
    @SerializedName("item") val itemList: List<PlaceItem>?
)

// 앱에서 실제로 사용할 장소 아이템
data class PlaceItem(
    @SerializedName("contentid") val contentId: String, // 고유 아이디
    @SerializedName("contenttypeid") val contentTypeId: String, //종 류
    @SerializedName("title") val title: String, // 이름
    @SerializedName("addr1") val address: String?, // 주소
    @SerializedName("firstimage") val imageUrl: String?, // 썸네일
    @SerializedName("mapx") val mapX: String?, // 경도
    @SerializedName("mapy") val mapY: String? // 위도
)