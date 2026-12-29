package com.msi.music.playback.equalizer.engine

import android.media.audiofx.Equalizer
import com.msi.music.core.model.equalizer.CompressorState
import com.msi.music.core.model.equalizer.EqBandCapabilities
import com.msi.music.core.model.equalizer.EqProfile
import com.msi.music.core.model.equalizer.LimiterState
import kotlin.math.roundToInt

class BasicEQEngine(sessionId: Int) : EQEngine(sessionId) {

    private var equalizer: Equalizer? = if (sessionId > 0) {
        execOpCatchingWithTag("Create Equalizer") {
            Equalizer(0, sessionId)
        }
    } else null

    override val isEnabled: Boolean
        get() = execOpCatching(equalizer, false) { it.enabled }

    override val isMBCSupported: Boolean = false
    override val isLimiterSupported: Boolean = false

    override val bandCapabilities: EqBandCapabilities
        get() = execOpCatching(equalizer, EqBandCapabilities.Empty) { eq ->
            val bandCount = eq.numberOfBands.toInt()
            val bandLevelRange = eq.bandLevelRange.map { (it / MILLIBELS_FACTOR).toFloat() }
            val bandFrequenciesInHz = (0 until bandCount).map {
                val centerFreqInMilliHertz = eq.getCenterFreq(it.toShort())
                (centerFreqInMilliHertz / MILLIHERTZ_FACTOR) // convert to Hz
            }
            EqBandCapabilities(
                bandRange = bandLevelRange[0]..bandLevelRange[1],
                bandConfigurations = setOf(
                    EqBandCapabilities.BandConfiguration(
                        bandCount = bandCount,
                        bandFrequenciesInHz = bandFrequenciesInHz.toIntArray()
                    )
                ),
                maxBandCountInNormalMode = bandCount
            )
        }

    override fun setEnabled(isEnabled: Boolean) {
        execOpCatching(equalizer, Unit) { eq ->
            if (eq.enabled != isEnabled) {
                eq.enabled = isEnabled
            }
        }
    }

    override fun setProfile(profile: EqProfile) {
        execOpCatching(equalizer, Unit) { eq ->
            val bandCount = eq.numberOfBands.toInt()
            if (bandCount > 0 && profile.isValid) {
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                val gains = mapProfileGainsToBandCount(profile, bandCount)
                for (i in 0 until bandCount) {
                    val gainDb = gains.getOrElse(i) { 0f }
                    val bandGainInMillibels = (gainDb * MILLIBELS_FACTOR).roundToInt().coerceIn(minMb, maxMb)
                    try {
                        eq.setBandLevel(i.toShort(), bandGainInMillibels.toShort())
                    } catch (_: Exception) {
                        // Ignore individual band failure to ensure remaining bands are processed
                    }
                }
            }
        }
    }

    override fun setBandGain(bandIndex: Int, bandGainInDecibels: Float) {
        execOpCatching(equalizer, Unit) { eq ->
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val bandGainInMillibels = (bandGainInDecibels * MILLIBELS_FACTOR).roundToInt().coerceIn(minMb, maxMb)
            eq.setBandLevel(bandIndex.toShort(), bandGainInMillibels.toShort())
        }
    }

    override fun setBandCount(bandCount: Int): Boolean = false

    override fun setInputGain(inputGain: Float): Boolean = false

    override fun setCompressorState(state: CompressorState): Boolean = false

    override fun setLimiterState(state: LimiterState): Boolean = false

    override fun release() {
        super.release()
        execOpCatching(equalizer, Unit) {
            it.release()
        }
        equalizer = null
    }

    companion object {
        private const val MILLIHERTZ_FACTOR = 1000
        private const val MILLIBELS_FACTOR = 100
    }
}
