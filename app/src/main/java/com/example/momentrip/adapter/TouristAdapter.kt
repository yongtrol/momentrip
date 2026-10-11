package com.example.momentrip.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.momentrip.R
import com.example.momentrip.model.PlaceItem

class TouristAdapter(
    private val places: MutableList<PlaceItem> = mutableListOf()
) : RecyclerView.Adapter<TouristAdapter.PlaceViewHolder>() {

    class PlaceViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvPlaceTitle)
        val address: TextView = view.findViewById(R.id.tvPlaceAddress)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): PlaceViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_tourist_place, parent, false)

        return PlaceViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: PlaceViewHolder,
        position: Int
    ) {
        val place = places[position]

        holder.title.text = place.title
        holder.address.text = place.address ?: "주소 정보 없음"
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
}