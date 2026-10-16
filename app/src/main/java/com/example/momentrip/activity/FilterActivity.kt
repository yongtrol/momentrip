package com.example.momentrip.activity

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.momentrip.BuildConfig
import com.example.momentrip.databinding.ActivityFilterBinding
import com.example.momentrip.network.RetrofitClient
import com.example.momentrip.repository.FilterRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.momentrip.adapter.TouristAdapter

class FilterActivity : AppCompatActivity() {

    // ViewBinding
    private lateinit var binding: ActivityFilterBinding
    private lateinit var touristAdapter: TouristAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // activity_main.xml과 연결
        binding = ActivityFilterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 관광지 목록 화면 연결
        touristAdapter = TouristAdapter()

        binding.rvTouristPlaces.apply {
            layoutManager = LinearLayoutManager(this@FilterActivity)
            adapter = touristAdapter
        }

        // 🧪 API 통신 및 필터링 동작 테스트 ("강릉" + "식도락" 필터)
        fetchFilteredData("", null)
    }

    private fun fetchFilteredData(keyword: String, selectedPreference: String?) {
        val apiKey = BuildConfig.TOUR_API_KEY

        // 선택된 취향 텍스트를 API 필터 코드로 변환 (예: "식도락" -> "39")
        val contentTypeId = selectedPreference?.let { FilterRepository.mapPreferenceToContentTypeId(it) }

        // lifecycleScope 사용으로 안전한 코루틴 비동기 처리
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = RetrofitClient.tourApiService.searchPlaces(
                    serviceKey = apiKey,
                    keyword = keyword,
                    contentTypeId = contentTypeId // 필터 조건 전달
                )

                if (response.isSuccessful) {
                    val places = response.body()?.response?.body?.items?.itemList ?: emptyList()
                    Log.d("FilterResult", "실제 조회된 개수: ${places.size}")

                    withContext(Dispatchers.Main) {
                        touristAdapter.submitList(places)

                        Log.d("FilterResult", "========================================")
                        Log.d("FilterResult", "검색 키워드: $keyword | 선택 취향: $selectedPreference (contentTypeId: $contentTypeId)")
                        Log.d("FilterResult", "조회된 장소 개수: ${places.size}")

                        // 상단 5개 항목 미리보기 로그 출력
                        places.take(5).forEachIndexed { index, place ->
                            Log.d("FilterResult", "[${index + 1}] ${place.title} - ${place.address}")
                        }
                        Log.d("FilterResult", "========================================")
                    }
                } else {
                    // 서버 응답 에러 (HTTP 400, 500 또는 인증 에러 등)
                    withContext(Dispatchers.Main) {
                        Log.e("FilterResult", "API 응답 실패 - 코드: ${response.code()}, 메시지: ${response.errorBody()?.string()}")
                    }
                }
            } catch (e: Exception) {
                // 네트워크 미연결, JSON 파싱 오류 등 예외 발생 시
                withContext(Dispatchers.Main) {
                    Log.e("FilterResult", "통신 중 예외 발생", e)
                }
            }
        }
    }
}