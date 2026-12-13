package com.lite.iptv

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ChannelAdapter(
    private val onChannelClick: (Int, Channel) -> Unit
) : RecyclerView.Adapter<ChannelAdapter.ViewHolder>() {

    private var items: List<Channel> = emptyList()
    private var playingIndex: Int = -1

    fun submitList(newItems: List<Channel>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun setPlayingIndex(index: Int) {
        val old = playingIndex
        playingIndex = index
        if (old in items.indices) notifyItemChanged(old)
        if (playingIndex in items.indices) notifyItemChanged(playingIndex)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_channel, parent, false) as TextView
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val channel = items[position]
        holder.textView.text = "${position + 1}. ${channel.name}"
        holder.textView.isSelected = (position == playingIndex)
        holder.textView.setOnClickListener {
            onChannelClick(position, channel)
        }
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)
}
