package com.example.momentrip.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

data class Schedule(
    val id: String = "",
    val name: String = "",
    val location: String = "",
    val timeLine: List<TimeLineItem> = emptyList(), // 일정 순서 및 상세 코스 리스트
    val updateTime: Timestamp = Timestamp.now(),
    val lastViewedAt: Timestamp? = null,   // 마지막으로 일정 화면을 연 시각 (홈 '최근 본 일정'용)

    @get:PropertyName("stime")
    @set:PropertyName("stime")
    var sTime: Timestamp? = null, // 출발 일시

    @get:PropertyName("etime")
    @set:PropertyName("etime")
    var eTime: Timestamp? = null  // 도착 일시
)

data class TimeLineItem(
    val order: Int = 1,                 // 1, 2, 3 순번 (좌측 배지 및 지도 핀 번호)
    val title: String = "",             // "센서활용프로그래밍중간고사", "점심식사"
    val placeName: String = "",         // 실제 주소
    val subLocation: String = "",       // "3호관 315호", "8호관 3층 학생식당"
    val latitude: Double = 0.0,         // 지도 마커 표시용 위도
    val longitude: Double = 0.0         // 지도 마커 표시용 경도
)