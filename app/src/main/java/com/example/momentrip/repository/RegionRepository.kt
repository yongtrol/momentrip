package com.example.momentrip.repository

/**
 * 지역 이름 / TourAPI 지역 코드 관리
 * - TouristAdapter 지역 배지, 취향(선호 지역), 검색 필터가 모두 같은 지역 이름을 쓰도록 한곳에서 관리
 */
object RegionRepository {

    // 취향 화면에서 고를 수 있는 지역 (TouristAdapter 배지와 동일한 10곳)
    val REGIONS = listOf(
        "서울", "인천", "대전", "대구", "광주", "부산", "울산",
        "경기", "강원", "충북", "충남", "경북", "경남", "전북", "전남", "제주"
    )

    /** 주소로 지역 이름 판별 (예: "서울특별시 용산구..." -> "서울") */
    fun regionOf(address: String?): String {
        val addr = address ?: ""
        return when {
            addr.startsWith("서울") -> "서울"
            addr.startsWith("인천") -> "인천"
            addr.startsWith("대전") -> "대전"
            addr.startsWith("대구") -> "대구"
            addr.startsWith("광주") -> "광주"
            addr.startsWith("부산") -> "부산"
            addr.startsWith("울산") -> "울산"
            addr.startsWith("세종") -> "충남" // 세종은 인접권인 충남(또는 별도 "세종" 추가 가능)으로 매핑
            addr.startsWith("경기") -> "경기"
            addr.startsWith("강원") || addr.contains("강릉") || addr.contains("속초") -> "강원"
            addr.startsWith("충북") || addr.startsWith("충청북도") || addr.contains("청주") || addr.contains("단양") -> "충북"
            addr.startsWith("충남") || addr.startsWith("충청남도") || addr.contains("천안") || addr.contains("공주") || addr.contains("보령") -> "충남"
            addr.startsWith("경북") || addr.startsWith("경상북도") || addr.contains("경주") -> "경북"
            addr.startsWith("경남") || addr.startsWith("경상남도") || addr.contains("창원") || addr.contains("거제") -> "경남"
            addr.startsWith("전북") || addr.startsWith("전라북도") || addr.contains("부안") -> "전북"
            addr.startsWith("전남") || addr.startsWith("전라남도") || addr.contains("신안") || addr.contains("진도") -> "전남"
            addr.startsWith("제주") -> "제주"
            addr.length >= 2 -> addr.substring(0, 2)
            else -> "전국"
        }
    }

    /** 지역 이름 -> TourAPI areaCode */
    fun areaCodeOf(region: String): String? = when (region) {
        "서울" -> "1"
        "인천" -> "2"
        "대전" -> "3"
        "대구" -> "4"
        "광주" -> "5"
        "부산" -> "6"
        "울산" -> "7"
        "세종" -> "8"
        "경기" -> "31"
        "강원" -> "32"
        "충북" -> "33"
        "충남" -> "34"
        "경북" -> "35"
        "경남" -> "36"
        "전북" -> "37"
        "전남" -> "38"
        "제주" -> "39"
        else -> null
    }
}
