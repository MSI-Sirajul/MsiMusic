package com.msi.music.core.appwidgets.config

import androidx.annotation.StringRes
import com.msi.music.core.appwidgets.WidgetData

interface WidgetValue {

    val name: String

    @get:StringRes
    val label: Int

    val requires: WidgetData?
        get() = null
}
