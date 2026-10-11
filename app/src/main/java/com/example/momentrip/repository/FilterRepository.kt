package com.example.momentrip.repository

object FilterRepository {

    // 1) 취향 태그 문자열 -> TourAPI contentTypeId 매핑
    fun mapPreferenceToContentTypeId(preference: String): String? {
        return when (preference) {
            "식도락" -> "39"
            "축제/행사" -> "15"
            "역사/문화재" -> "14"
            "자연/힐링" -> "12"
            "액티비티" -> "28"
            else -> null // "가성비" 등 매핑 코드가 없는 항목은 null 전달하여 전체 조회
        }
    }

    // 2) 사용자 취향 리스트 중 첫 번째 항목을 대표 필터 코드로 추출하는 함수
    fun getPrimaryContentTypeId(preferences: List<String>): String? {
        for (pref in preferences) {
            val code = mapPreferenceToContentTypeId(pref)
            if (code != null) return code
        }
        return null
    }
}