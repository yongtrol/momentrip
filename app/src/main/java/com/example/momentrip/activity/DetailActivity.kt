package com.example.momentrip.activity

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.momentrip.R
import com.example.momentrip.dialog.AddScheduleDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class DetailActivity : AppCompatActivity() {

    private lateinit var ivDetailPhoto: ImageView
    private lateinit var tvDetailTitle: TextView
    private lateinit var tvDetailOverview: TextView
    private lateinit var tvDetailAddress: TextView
    private lateinit var btnOpenMap: Button
    private lateinit var btnAddSchedule: Button
    private lateinit var btnBack: ImageButton
    private val serviceKey = "f02d8e4d16627876914209a4f92baf3e6c511ec0ac6129a6ae30d36b1da13d19"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)

        val latitude = intent.getStringExtra("mapY")?.toDoubleOrNull()
            ?: intent.getStringExtra("latitude")?.toDoubleOrNull()
            ?: intent.getDoubleExtra("mapY", 0.0).takeIf { it != 0.0 }
            ?: intent.getDoubleExtra("latitude", 0.0)

        val longitude = intent.getStringExtra("mapX")?.toDoubleOrNull()
            ?: intent.getStringExtra("longitude")?.toDoubleOrNull()
            ?: intent.getDoubleExtra("mapX", 0.0).takeIf { it != 0.0 }
            ?: intent.getDoubleExtra("longitude", 0.0)

        ivDetailPhoto = findViewById(R.id.ivDetailPhoto)
        tvDetailTitle = findViewById(R.id.tvDetailTitle)
        tvDetailOverview = findViewById(R.id.tvDetailOverview)
        tvDetailAddress = findViewById(R.id.tvDetailAddress)
        btnOpenMap = findViewById(R.id.btnOpenMap)
        btnAddSchedule = findViewById(R.id.btnAddSchedule)
        btnBack = findViewById(R.id.btnBack)

        btnBack.setOnClickListener { finish() }

        btnOpenMap.visibility = if (latitude != 0.0 || longitude != 0.0) View.VISIBLE else View.GONE

        btnOpenMap.setOnClickListener {
            openInNaverMap(
                placeName = tvDetailTitle.text.toString(),
                address = tvDetailAddress.text.toString()
            )
        }

        val contentId = intent.getStringExtra("contentId") ?: ""
        val address = intent.getStringExtra("address") ?: ""
        val rawAddress = intent.getStringExtra("address")?.trim().orEmpty()
        val title = intent.getStringExtra("title")?.trim().orEmpty().ifEmpty { "여행지" }
        val displayAddress = rawAddress.ifEmpty {
            title.split("\\s+".toRegex()).firstOrNull() ?: "위치 정보 없음"
        }
        val imageUrl = intent.getStringExtra("imageUrl") ?: ""

        tvDetailTitle.text = title
        tvDetailAddress.text = displayAddress
        tvDetailOverview.text = "상세 정보를 불러오는 중입니다..."


        if (imageUrl.isNotEmpty()) {
            Glide.with(this)
                .load(imageUrl)
                .into(ivDetailPhoto)
        }


        if (contentId.isNotEmpty()) {
            fetchRealOverview(contentId, address, title)
        } else {
            val defaultText = if (address.isNotEmpty()) "📍 위치\n$address\n\n상세 정보가 없습니다." else "상세 정보가 없습니다."
            tvDetailOverview.text = defaultText
        }


        btnAddSchedule.setOnClickListener {
            val dialog = AddScheduleDialog.newInstance(
                placeTitle = tvDetailTitle.text.toString(),
                address = displayAddress,
                latitude = latitude,
                longitude = longitude
            )
            dialog.show(supportFragmentManager, "AddScheduleDialog")
        }
    }

    private fun fetchRealOverview(contentId: String, address: String, title: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val urlStr = "https://apis.data.go.kr/B551011/KorService2/detailCommon2" +
                        "?serviceKey=$serviceKey" +
                        "&MobileOS=AND" +
                        "&MobileApp=DreamTravel" +
                        "&_type=json" +
                        "&contentId=$contentId"

                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }

                val responseCode = conn.responseCode
                val responseText = if (responseCode == 200) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                }

                val json = JSONObject(responseText)
                val bodyObj = json.optJSONObject("response")?.optJSONObject("body")

                var overviewText = ""

                val itemsObj = bodyObj?.optJSONObject("items")
                if (itemsObj != null) {
                    val itemArray = itemsObj.optJSONArray("item")
                    val itemSingle = itemsObj.optJSONObject("item")

                    val targetItem = when {
                        itemArray != null && itemArray.length() > 0 -> itemArray.getJSONObject(0)
                        itemSingle != null -> itemSingle
                        else -> null
                    }
                    overviewText = targetItem?.optString("overview", "") ?: ""
                }


                val cleanOverview = if (overviewText.trim().isNotEmpty()) {
                    var formatted = overviewText
                        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                        .replace("&nbsp;", " ")
                        .replace("&gt;", ">")
                        .replace("&lt;", "<")
                        .replace("&amp;", "&")
                        .trim()

                    // API 원문에 줄바꿈이 전혀 없는 경우 마침표(". ") 기준으로 문단 나누기
                    if (!formatted.contains("\n")) {
                        formatted = formatted.replace(". ", ".\n\n")
                    }
                    else if (!formatted.contains("\n\n")) {
                        formatted = formatted.replace(". ", ".\n")
                    }
                    formatted
                } else {
                    "대한민국 대표 명소 '$title'입니다."
                }

                val fullResultText = if (address.isNotEmpty()) {
                    "$cleanOverview"
                } else {
                    cleanOverview
                }

                withContext(Dispatchers.Main) {
                    tvDetailOverview.text = fullResultText
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    tvDetailOverview.text = if (address.isNotEmpty()) "위치\n$address\n\n상세 정보를 불러오지 못했습니다." else "상세 정보를 불러오지 못했습니다."
                }
            }
        }
    }

    private fun openInNaverMap(placeName: String, address: String) {
        // 주소에서 앞 두 단어(예: "부산광역시 해운대구")만 추출해 검색 정확도 향상
        val regionPrefix = address.trim()
            .split("\\s+".toRegex())
            .take(2)
            .joinToString(" ")

        // 이미 장소명에 지역명이 포함되어 있으면 중복 방지
        val searchQuery = if (regionPrefix.isNotBlank() && !placeName.contains(regionPrefix)) {
            "$regionPrefix $placeName"
        } else {
            placeName
        }

        val url = "nmap://search?query=${android.net.Uri.encode(searchQuery)}&appname=$packageName"
        val intent = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse(url)
        ).apply {
            addCategory(android.content.Intent.CATEGORY_BROWSABLE)
        }

        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            Toast.makeText(this, "네이버 지도 앱이 필요합니다.", Toast.LENGTH_SHORT).show()
            try {
                startActivity(
                    android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("market://details?id=com.nhn.android.nmap")
                    )
                )
            } catch (e2: android.content.ActivityNotFoundException) {
                startActivity(
                    android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://play.google.com/store/apps/details?id=com.nhn.android.nmap")
                    )
                )
            }
        }
    }

}