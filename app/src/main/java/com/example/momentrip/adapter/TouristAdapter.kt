package com.example.momentrip.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.example.momentrip.R
import com.example.momentrip.model.PlaceItem

class TouristAdapter(
    private val places: MutableList<PlaceItem> = mutableListOf(),
    private val onItemClick: ((PlaceItem) -> Unit)? = null
) : RecyclerView.Adapter<TouristAdapter.PlaceViewHolder>() {

    class PlaceViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val thumb: ImageView = view.findViewById(R.id.ivPlaceThumb)
        val region: TextView = view.findViewById(R.id.tvPlaceRegion)
        val tag: TextView = view.findViewById(R.id.tvPlaceTag)
        val title: TextView = view.findViewById(R.id.tvPlaceTitle)
        val address: TextView = view.findViewById(R.id.tvPlaceAddr)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): PlaceViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_place, parent, false)
        return PlaceViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: PlaceViewHolder,
        position: Int
    ) {
        val place = places[position]

        holder.title.text = place.title ?: "이름 없음"
        holder.address.text = if (!place.address.isNullOrBlank()) place.address else "주소 정보 없음"

        // 2. 지역 배지 (주소의 첫 단어 파싱: 예 "서울특별시 용산구..." -> "서울")
        val addr = place.address ?: ""
        val region = when {
            addr.startsWith("제주") -> "제주"
            addr.startsWith("강원") || addr.contains("강릉") || addr.contains("속초") -> "강원"
            addr.startsWith("부산") -> "부산"
            addr.startsWith("서울") -> "서울"
            addr.startsWith("경기") -> "경기"
            addr.startsWith("인천") -> "인천"
            addr.startsWith("경북") || addr.contains("경주") -> "경북"
            addr.startsWith("전남") || addr.contains("신안") || addr.contains("진도") -> "전남"
            addr.startsWith("경남") || addr.contains("창원") || addr.contains("거제") -> "경남"
            addr.startsWith("전북") || addr.contains("부안") -> "전북"
            addr.length >= 2 -> addr.substring(0, 2)
            else -> "전국"
        }
        holder.region.text = region

        // 3. 카테고리 태그 (contentTypeId 매핑 또는 기본 태그)
        holder.tag.text = getCategoryName(place.contentTypeId)

        // 4. 썸네일 이미지 로드 (Glide)
        if (!place.imageUrl.isNullOrEmpty()) {
            Glide.with(holder.itemView.context)
                .load(place.imageUrl)
                .placeholder(R.drawable.bg_search_box)
                .error(R.drawable.momentrip_title_img)
                .transition(DrawableTransitionOptions.withCrossFade())
                .into(holder.thumb)
        } else {
            // 이미지 URL이 없을 때는 더미 이미지 적용
            holder.thumb.setImageResource(R.drawable.momentrip_title_img)
        }

        // 5. 클릭 이벤트
        holder.itemView.setOnClickListener {
            onItemClick?.invoke(place)
        }
    }

    override fun getItemCount(): Int = places.size

    fun submitList(newPlaces: List<PlaceItem>) {
            places.clear()
            places.addAll(newPlaces)
            notifyDataSetChanged()

            android.util.Log.d(
                "TouristAdapter",
                "전달받은 개수: ${newPlaces.size}, 어댑터 보유 개수: ${places.size}"
            )
    }
    private fun getCategoryName(typeId: String?): String {
        return when (typeId) {
            "12" -> "#관광지"
            "14" -> "#문화시설"
            "15" -> "#축제공연"
            "28" -> "#레포츠"
            "32" -> "#숙박"
            "38" -> "#쇼핑"
            "39" -> "#음식점"
            else -> "#추천여행지"
        }
    }
}