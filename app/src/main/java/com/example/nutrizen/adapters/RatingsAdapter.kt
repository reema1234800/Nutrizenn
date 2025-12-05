package com.example.nutrizen.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.nutrizen.R

data class RatingItem(
    val rating: Int,
    val symptoms: List<String>,
    val notes: String,
    val userName: String = "مستخدم"
)

class RatingsAdapter(private var ratings: List<RatingItem>) :
    RecyclerView.Adapter<RatingsAdapter.RatingViewHolder>() {

    class RatingViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvRating: TextView = view.findViewById(R.id.tvRating)
        val tvSymptoms: TextView = view.findViewById(R.id.tvSymptoms)
        val tvNotes: TextView = view.findViewById(R.id.tvNotes)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RatingViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_rating, parent, false)
        return RatingViewHolder(view)
    }

    override fun onBindViewHolder(holder: RatingViewHolder, position: Int) {
        val rating = ratings[position]

        holder.tvRating.text = "⭐ ".repeat(rating.rating)
        holder.tvSymptoms.text = "الأعراض: ${rating.symptoms.joinToString(", ")}"
        holder.tvNotes.text = if (rating.notes.isNotEmpty()) "ملاحظات: ${rating.notes}" else ""
    }

    override fun getItemCount() = ratings.size

    fun updateRatings(newRatings: List<RatingItem>) {
        ratings = newRatings
        notifyDataSetChanged()
    }
}