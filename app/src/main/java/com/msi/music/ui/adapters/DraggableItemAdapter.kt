/*
 * Copyright (c) 2024 MSi Martínez Alvarado
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.msi.music.ui.adapters

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.msi.music.databinding.PreferenceDialogDraggableItemBinding
import com.msi.music.util.SwipeAndDragHelper
import kotlin.properties.Delegates
import kotlin.reflect.KProperty

open class DraggableItemAdapter<T>(items: MutableList<T>) :
    RecyclerView.Adapter<DraggableItemAdapter.ViewHolder>(),
    SwipeAndDragHelper.ActionCompletionContract {

    var items by Delegates.observable(items) { _: KProperty<*>, _: MutableList<T>, _: MutableList<T> ->
        notifyDataSetChanged()
    }

    private val touchHelper: ItemTouchHelper = ItemTouchHelper(SwipeAndDragHelper(this))

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = PreferenceDialogDraggableItemBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.dragView.setOnTouchListener { _: View?, event: MotionEvent ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                touchHelper.startDrag(holder)
            }
            false
        }
    }

    override fun getItemCount(): Int {
        return items.size
    }

    override fun onViewMoved(oldPosition: Int, newPosition: Int) {
        val categoryInfo = items[oldPosition]
        items.removeAt(oldPosition)
        items.add(newPosition, categoryInfo)
        notifyItemMoved(oldPosition, newPosition)
    }

    fun attachToRecyclerView(recyclerView: RecyclerView?) {
        touchHelper.attachToRecyclerView(recyclerView)
    }

    class ViewHolder(val binding: PreferenceDialogDraggableItemBinding) : RecyclerView.ViewHolder(binding.root) {
        val checkBox: CheckBox get() = binding.checkbox
        val title: TextView get() = binding.title
        val dragView: View get() = binding.dragView
    }
}

