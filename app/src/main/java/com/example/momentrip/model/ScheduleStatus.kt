package com.example.momentrip.model

import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 일정 상태 구분 (여행 '마지막 날짜' 기준으로 지났는지 판단)
 *
 * - UPCOMING : 아직 시작 전            → "D-3"
 * - TODAY    : 당일치기 일정이 오늘     → "D-Day"
 * - ONGOING  : 여러 날 여행이 진행 중   → "진행 중" (시작일이 오늘인 여러 날 여행 포함)
 * - PAST     : 마지막 날짜가 지남       → "지난 일정"
 * - UNDATED  : 날짜 미정              → "날짜 미정"
 */
enum class ScheduleStatus(val label: String) {
    UPCOMING(""), TODAY("D-Day"), ONGOING("진행 중"), PAST("지난 일정"), UNDATED("날짜 미정");

    /** 지나가지 않은(다가오는/오늘/진행 중) 일정인지 */
    val isActive: Boolean get() = this == UPCOMING || this == TODAY || this == ONGOING

    companion object {
        private fun Timestamp.toLocalDate(): LocalDate =
            toDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()

        fun of(schedule: Schedule, today: LocalDate = LocalDate.now()): ScheduleStatus {
            val start = schedule.sTime?.toLocalDate() ?: return UNDATED
            val end = schedule.eTime?.toLocalDate() ?: start   // 종료일이 없으면 당일치기로 봄

            return when {
                end.isBefore(today) -> PAST
                start.isAfter(today) -> UPCOMING
                start == end -> TODAY          // 당일치기 + 오늘
                else -> ONGOING                // 여러 날 여행 기간 안
            }
        }

        /** 배지 문구: 시작 전이면 "D-n", 그 외는 상태 이름 */
        fun badgeText(schedule: Schedule, today: LocalDate = LocalDate.now()): String {
            val status = of(schedule, today)
            if (status != UPCOMING) return status.label
            val start = schedule.sTime!!.toLocalDate()
            return "D-${ChronoUnit.DAYS.between(today, start)}"
        }
    }
}
