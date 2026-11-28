package com.example.momentrip.model

import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class ScheduleStatus(val label: String) {
    UPCOMING(""), TODAY("D-Day"), ONGOING("진행 중"), PAST(""), UNDATED("날짜 미정");

    val isActive: Boolean get() = this == UPCOMING || this == TODAY || this == ONGOING

    companion object {
        private fun Timestamp.toLocalDate(): LocalDate =
            toDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()

        fun of(schedule: Schedule, today: LocalDate = LocalDate.now()): ScheduleStatus {
            val start = schedule.sTime?.toLocalDate() ?: return UNDATED
            val end = schedule.eTime?.toLocalDate() ?: start

            return when {
                end.isBefore(today) -> PAST
                start.isAfter(today) -> UPCOMING
                start == end -> TODAY
                else -> ONGOING
            }
        }

        /** 배지 문구: 시작 전 "D-n", 지났으면 "D+n", 그 외 상태 라벨 */
        fun badgeText(schedule: Schedule, today: LocalDate = LocalDate.now()): String {
            val status = of(schedule, today)
            return when (status) {
                UPCOMING -> {
                    val start = schedule.sTime!!.toLocalDate()
                    "D-${ChronoUnit.DAYS.between(today, start)}"
                }
                PAST -> {
                    val start = schedule.sTime!!.toLocalDate()
                    val end = schedule.eTime?.toLocalDate() ?: start
                    "D+${ChronoUnit.DAYS.between(end, today)}"
                }
                else -> status.label
            }
        }
    }
}