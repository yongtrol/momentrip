package com.example.momentrip.dialog

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.FragmentManager
import com.example.momentrip.R
import com.example.momentrip.model.Schedule
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class EditScheduleDialog(
    private val context: Context,
    private val fragmentManager: FragmentManager,
    private val userId: String,
    private val schedule: Schedule,
    private val onUpdated: (Schedule) -> Unit
) {
    private val db = FirebaseFirestore.getInstance()
    private val dateFormatter = SimpleDateFormat("yyyy.MM.dd", Locale.KOREA)

    fun show() {
        val dp = context.resources.displayMetrics.density
        var editedStart: Timestamp? = schedule.sTime
        var editedEnd: Timestamp? = schedule.eTime

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val padH = (20 * dp).toInt()
            val padV = (12 * dp).toInt()
            setPadding(padH, padV, padH, 0)
        }

        fun createLabel(text: String, topMarginDp: Int = 0): TextView {
            return TextView(context).apply {
                this.text = text
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#64748B"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (topMarginDp * dp).toInt()
                    bottomMargin = (4 * dp).toInt()
                }
            }
        }

        val etName = EditText(context).apply {
            hint = "일정 이름"
            setText(schedule.name)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT
            isSingleLine = true
        }

        val etLocation = EditText(context).apply {
            hint = "여행 장소 (예: 부산, 제주도)"
            setText(schedule.location)
            inputType = InputType.TYPE_CLASS_TEXT
            isSingleLine = true
        }

        fun formatRange(s: Timestamp?, e: Timestamp?): String {
            val sStr = dateFormatter.format(s?.toDate())
            val eStr = dateFormatter.format(e?.toDate())
            return if (sStr == eStr) "$sStr (당일치기)" else "$sStr ~ $eStr"
        }

        val etDateRange = EditText(context).apply {
            hint = "여행 기간 선택"
            setText(formatRange(editedStart, editedEnd))
            isFocusable = false
            isClickable = true
        }

        etDateRange.setOnClickListener {
            val picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText("여행 기간 수정")
                .setTheme(R.style.CustomMaterialCalendarTheme)
                .setSelection(
                    androidx.core.util.Pair(editedStart?.toDate()?.time, editedEnd?.toDate()?.time)
                )
                .build()

            picker.addOnPositiveButtonClickListener { selection ->
                val first = selection?.first ?: return@addOnPositiveButtonClickListener
                val second = selection.second ?: return@addOnPositiveButtonClickListener

                val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))

                utcCal.time = Date(first)
                val startCal = Calendar.getInstance().apply {
                    set(utcCal.get(Calendar.YEAR), utcCal.get(Calendar.MONTH), utcCal.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }

                utcCal.time = Date(second)
                val endCal = Calendar.getInstance().apply {
                    set(utcCal.get(Calendar.YEAR), utcCal.get(Calendar.MONTH), utcCal.get(Calendar.DAY_OF_MONTH), 23, 59, 59)
                    set(Calendar.MILLISECOND, 999)
                }

                editedStart = Timestamp(startCal.time)
                editedEnd = Timestamp(endCal.time)
                etDateRange.setText(formatRange(editedStart, editedEnd))
            }
            picker.show(fragmentManager, "EDIT_DATE_RANGE_PICKER")
        }

        val itemMargin = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = (10 * dp).toInt() }

        container.addView(createLabel("일정 이름", topMarginDp = 0))
        container.addView(etName, itemMargin)

        container.addView(createLabel("여행 장소", topMarginDp = 12))
        container.addView(etLocation, itemMargin)

        container.addView(createLabel("여행 기간", topMarginDp = 12))
        container.addView(
            etDateRange,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        AlertDialog.Builder(context)
            .setTitle("일정 정보 수정")
            .setView(container)
            .setPositiveButton("저장") { _, _ ->
                val newName = etName.text.toString().trim()
                val newLocation = etLocation.text.toString().trim()

                if (newName.isEmpty()) {
                    Toast.makeText(context, "일정 이름을 입력해 주세요.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (newLocation.isEmpty()) {
                    Toast.makeText(context, "여행 장소를 입력해 주세요.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val now = Timestamp.now()
                db.collection("users")
                    .document(userId)
                    .collection("schedule")
                    .document(schedule.id)
                    .update(
                        mapOf(
                            "name" to newName,
                            "location" to newLocation,
                            "sTime" to editedStart,
                            "eTime" to editedEnd,
                            "updateTime" to now
                        )
                    )
                    .addOnSuccessListener {
                        val updated = schedule.copy(
                            name = newName,
                            location = newLocation,
                            sTime = editedStart,
                            eTime = editedEnd,
                            updateTime = now
                        )
                        Toast.makeText(context, "일정 정보가 수정되었습니다.", Toast.LENGTH_SHORT).show()
                        onUpdated(updated)
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(context, "수정에 실패했습니다: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("취소", null)
            .show()
    }
}