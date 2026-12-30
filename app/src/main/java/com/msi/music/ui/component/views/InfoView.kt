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

package com.msi.music.ui.component.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.TextView
import com.msi.music.R
import com.msi.music.databinding.InfoItemHorizontalBinding
import com.msi.music.databinding.InfoItemVerticalBinding

/**
 * @author MSi M. A. (Sirajul)
 */
class InfoView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    FrameLayout(context, attrs, defStyleAttr) {

    private var titleView: TextView? = null
    private var textView: TextView? = null

    init {
        if (background == null && foreground == null) {
            setWillNotDraw(true)
        }
        val inflater = LayoutInflater.from(context)
        val ta = getContext().obtainStyledAttributes(attrs, R.styleable.InfoView)
        try {
            val style = ta.getInt(R.styleable.InfoView_infoStyle, STYLE_HOR)
            if (style == STYLE_HOR) {
                val binding = InfoItemHorizontalBinding.inflate(inflater, this, true)
                titleView = binding.title
                textView = binding.text
            } else {
                val binding = InfoItemVerticalBinding.inflate(inflater, this, true)
                titleView = binding.title
                textView = binding.text
            }
            titleView?.text = ta.getString(R.styleable.InfoView_infoTitle)
            if (ta.hasValue(R.styleable.InfoView_infoTitleColor)) {
                titleView?.setTextColor(ta.getColorStateList(R.styleable.InfoView_infoTitleColor))
            }
            textView?.text = ta.getString(R.styleable.InfoView_infoText)
            if (ta.hasValue(R.styleable.InfoView_infoTextColor)) {
                textView?.setTextColor(ta.getColorStateList(R.styleable.InfoView_infoTextColor))
            }
        } finally {
            ta.recycle()
        }
    }

    fun setTitle(title: CharSequence) {
        titleView?.text = title
    }

    fun setText(textRes: Int) {
        textView?.setText(textRes)
    }

    fun setText(text: CharSequence) {
        textView?.text = text
    }

    companion object {
        private const val STYLE_HOR = 0
        private const val STYLE_VER = 1
    }
}