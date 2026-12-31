/*
 * Copyright (c) 2019 Hemanth Savarala.
 *
 * Licensed under the GNU General Public License v3
 *
 * This is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by
 *  the Free Software Foundation either version 3 of the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 */

package com.msi.music.ui.component.transform

import android.view.View
import androidx.core.view.isVisible
import androidx.viewpager.widget.ViewPager

/**
 * Created by xgc1986 on 2/Apr/2016
 */

class ParallaxPagerTransformer(private val id: Int) : ViewPager.PageTransformer {
    private var speed = 0.2f

    override fun transformPage(page: View, position: Float) {
        val parallaxView = (page.getTag(id) as? View)
            ?: page.findViewById<View>(id)?.also { page.setTag(id, it) }
        page.apply {
            if (position > -1f && position < 1f) {
                setWillNotDraw(false)
                isVisible = true
                if (parallaxView != null) {
                    val width = parallaxView.width.toFloat()
                    parallaxView.translationX = -(position * width * speed)
                    scaleX = 1f
                    scaleY = 1f
                }
            } else {
                setWillNotDraw(true)
                isVisible = false
            }
        }
    }

    fun setSpeed(speed: Float) {
        this.speed = speed
    }
}
