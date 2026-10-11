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
    @SerializedName("contentid") val contentId: String,
    @SerializedName("contenttypeid") val contentTypeId: String,
    @SerializedName("title") val title: String,
    @SerializedName("addr1") val address: String?,
    @SerializedName("firstimage") val imageUrl: String?,
    @SerializedName("mapx") val mapX: String?,
    @SerializedName("mapy") val mapY: String?
)