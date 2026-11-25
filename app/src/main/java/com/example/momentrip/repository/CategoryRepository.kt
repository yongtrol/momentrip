package com.example.momentrip.repository

/**
 * 취향 카테고리 관리 (취향 화면 · 내 취향 탭 · 검색 칩이 모두 같은 이름을 쓰도록)
 */
object CategoryRepository {

    /** TourAPI 조회 조건: contentTypeId(관광타입) + lclsSystm1(신분류체계 대분류) */
    data class Query(val contentTypeId: String?, val lclsSystm1: String?)

    // 화면에 보이는 카테고리 이름 (# 없이 통일)
    val CATEGORIES = listOf("자연/힐링", "식도락", "문화시설", "축제/행사", "액티비티", "역사/문화재")

    /**
     * 예전에 저장된 이름 -> 현재 이름
     * (Firestore에 "#자연 #힐링", "#가성비" 등으로 저장된 기존 사용자 데이터 호환)
     */
    private val legacyNames = mapOf(
        "#자연 #힐링" to "자연/힐링",
        "#식도락" to "식도락",
        "#가성비" to "문화시설",
        "가성비" to "문화시설",
        "#축제 #행사" to "축제/행사",
        "#액티비티" to "액티비티",
        "#역사 #문화재" to "역사/문화재"
    )

    fun normalize(name: String): String = legacyNames[name.trim()] ?: name.trim()

    /**
     * 카테고리 -> TourAPI 조회 조건
     * - 자연/힐링  : 신분류 NA(자연관광)
     * - 역사/문화재: 신분류 HS(역사관광)
     *   (둘 다 예전엔 관광지(12)로 같은 결과가 나왔음)
     */
    fun queryOf(category: String): Query? = when (normalize(category)) {
        "자연/힐링" -> Query(contentTypeId = null, lclsSystm1 = "NA")
        "역사/문화재" -> Query(contentTypeId = null, lclsSystm1 = "HS")
        "문화시설" -> Query(contentTypeId = "14", lclsSystm1 = null)
        "축제/행사" -> Query(contentTypeId = "15", lclsSystm1 = null)
        "액티비티" -> Query(contentTypeId = "28", lclsSystm1 = null)
        "식도락" -> Query(contentTypeId = "39", lclsSystm1 = null)
        else -> null
    }
}
