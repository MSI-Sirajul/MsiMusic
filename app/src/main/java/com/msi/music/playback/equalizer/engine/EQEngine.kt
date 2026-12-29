@file:Suppress("DEPRECATION")
package com.msi.music.playback.equalizer.engine

import android.media.audiofx.BassBoost
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.util.Log
import androidx.annotation.CallSuper
import com.msi.music.core.model.equalizer.BassBoostState
import com.msi.music.core.model.equalizer.CompressorState
import com.msi.music.core.model.equalizer.EqBandCapabilities
import com.msi.music.core.model.equalizer.EqProfile
import com.msi.music.core.model.equalizer.LimiterState
import com.msi.music.core.model.equalizer.LoudnessGainState
import com.msi.music.core.model.equalizer.VirtualizerState

abstract class EQEngine(val sessionId: Int) {

    private val bassBoost: BassBoost? = if (sessionId > 0) {
        execOpCatchingWithTag("Create BassBoost") { BassBoost(0, sessionId) }
    } else null

    private val virtualizer: Virtualizer? = if (sessionId > 0) {
        execOpCatchingWithTag("Create Virtualizer") { Virtualizer(0, sessionId) }
    } else null

    private val loudnessEnhancer: LoudnessEnhancer? = if (sessionId > 0) {
        execOpCatchingWithTag("Create LoudnessEnhancer") { LoudnessEnhancer(sessionId) }
    } else null

    abstract val isEnabled: Boolean
    abstract val isMBCSupported: Boolean
    abstract val isLimiterSupported: Boolean
    abstract val bandCapabilities: EqBandCapabilities
    abstract fun setEnabled(isEnabled: Boolean)
    abstract fun setProfile(profile: EqProfile)
    abstract fun setBandGain(bandIndex: Int, bandGainInDecibels: Float)
    abstract fun setBandCount(bandCount: Int): Boolean
    abstract fun setInputGain(inputGain: Float): Boolean
    abstract fun setCompressorState(state: CompressorState): Boolean
    abstract fun setLimiterState(state: LimiterState): Boolean

    fun setVirtualizerState(state: VirtualizerState): Boolean {
        return execOpCatching(virtualizer, false) { v ->
            if (v.enabled != state.enabled) {
                v.enabled = state.enabled
            }
            if (state.enabled) {
                val roundedStrength = state.strength.toInt().toShort()
                v.setStrength(roundedStrength)
            } else {
                v.setStrength(0)
            }
            true
        }
    }

    fun setBassBoostState(state: BassBoostState): Boolean {
        return execOpCatching(bassBoost, false) { bb ->
            if (bb.enabled != state.enabled) {
                bb.enabled = state.enabled
            }
            if (state.enabled) {
                val roundedStrength = state.strength.toInt().toShort()
                bb.setStrength(roundedStrength)
            } else {
                bb.setStrength(0)
            }
            true
        }
    }

    fun setLoudnessGainState(state: LoudnessGainState): Boolean {
        return execOpCatching(loudnessEnhancer, false) { le ->
            if (le.enabled != state.enabled) {
                le.enabled = state.enabled
            }
            if (state.enabled) {
                val targetGain = (state.gainInDb * 100).coerceIn(0f, 4000f)
                le.setTargetGain(targetGain.toInt())
            } else {
                le.setTargetGain(0)
            }
            true
        }
    }

    protected fun mapProfileGainsToBandCount(profile: EqProfile, targetBandCount: Int): FloatArray {
        if (targetBandCount <= 0) return floatArrayOf()
        if (profile.numberOfBands == targetBandCount) return profile.levels
        if (profile.numberOfBands == 0) return FloatArray(targetBandCount)

        val result = FloatArray(targetBandCount)
        val srcCount = profile.numberOfBands
        for (i in 0 until targetBandCount) {
            val t = if (targetBandCount > 1) i.toFloat() / (targetBandCount - 1) else 0.5f
            val srcPos = t * (srcCount - 1)
            val idx = srcPos.toInt().coerceIn(0, srcCount - 1)
            val nextIdx = (idx + 1).coerceAtMost(srcCount - 1)
            val frac = srcPos - idx
            result[i] = profile.levels[idx] * (1f - frac) + profile.levels[nextIdx] * frac
        }
        return result
    }

    @CallSuper
    open fun release() {
        bassBoost?.release()
        virtualizer?.release()
        loudnessEnhancer?.release()
    }

    protected inline fun <R> execOpCatchingWithTag(tag: String, callback: () -> R): R? {
        synchronized(this) {
            return try {
                callback()
            } catch (t: Throwable) {
                Log.d("EQEngine", "$tag operation failed!", t)
                null
            }
        }
    }

    protected inline fun <A, reified R> execOpCatching(argument: A?, default: R, callback: (A) -> R): R {
        synchronized(this) {
            if (argument == null)
                return default

            return try {
                callback(argument)
            } catch (t: Throwable) {
                Log.d("EQEngine", "EQ operation failed!", t)
                default
            }
        }
    }
}
