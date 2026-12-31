package com.msi.music.ui.component.transform

import android.view.View
import androidx.core.view.isVisible
import androidx.viewpager.widget.ViewPager

class VerticalStackTransformer : ViewPager.PageTransformer {
    override fun transformPage(page: View, position: Float) {
        page.apply {
            when {
                position <= -1f || position >= 2f -> {
                    setWillNotDraw(true)
                    isVisible = false
                }
                position >= 0f -> {
                    setWillNotDraw(false)
                    isVisible = true
                    scaleX = (0.9f - 0.05f * position)
                    scaleY = 0.9f
                    translationX = -width * position
                    translationY = -30 * position
                }
                else -> {
                    setWillNotDraw(false)
                    isVisible = true
                    scaleX = 1f
                    scaleY = 1f
                    translationX = 0f
                    translationY = 0f
                }
            }
        }
    }
}