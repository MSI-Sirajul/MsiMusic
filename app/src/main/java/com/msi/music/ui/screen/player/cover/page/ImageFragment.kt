package com.msi.music.ui.screen.player.cover.page

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.os.BundleCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updateMarginsRelative
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import coil3.dispose
import coil3.request.Disposable
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.google.android.material.card.MaterialCardView
import com.google.android.material.imageview.ShapeableImageView
import com.msi.music.R
import com.msi.music.coil.songImage
import com.msi.music.core.model.PaletteColor
import com.msi.music.core.model.theme.NowPlayingScreen
import com.msi.music.core.palette.PaletteProcessor
import com.msi.music.data.model.Song
import com.msi.music.databinding.FragmentAlbumCoverBinding
import com.msi.music.databinding.FragmentAlbumCoverCarouselBinding
import com.msi.music.databinding.FragmentAlbumCoverDefaultBinding
import com.msi.music.databinding.FragmentAlbumCoverM3Binding
import com.msi.music.databinding.FragmentAlbumCoverPeekBinding
import com.msi.music.extensions.EXTRA_SONG
import com.msi.music.extensions.resources.setCornerRadius
import com.msi.music.extensions.withArgs
import com.msi.music.util.Preferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ImageFragment : Fragment() {

    private var isColorReady = false
    private lateinit var color: PaletteColor
    private lateinit var song: Song
    private var colorReceiver: ColorReceiver? = null
    private var request = 0

    private var disposable: Disposable? = null
    private var albumCover: ImageView? = null
    private var albumCoverCard: MaterialCardView? = null

    private val nowPlayingScreen: NowPlayingScreen
        get() = Preferences.nowPlayingScreen

    private fun getLayoutWithPlayerTheme(): Int {
        if (nowPlayingScreen.supportsCarouselEffect) {
            if (Preferences.isCarouselEffect) {
                return R.layout.fragment_album_cover_carousel
            }
        }
        return nowPlayingScreen.albumCoverLayoutRes
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        song = BundleCompat.getParcelable(requireArguments(), EXTRA_SONG, Song::class.java)!!
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return when (getLayoutWithPlayerTheme()) {
            R.layout.fragment_album_cover_carousel -> {
                val binding = FragmentAlbumCoverCarouselBinding.inflate(inflater, container, false)
                albumCover = binding.playerImage
                albumCoverCard = binding.playerImageCard
                binding.root
            }
            R.layout.fragment_album_cover_default -> {
                val binding = FragmentAlbumCoverDefaultBinding.inflate(inflater, container, false)
                albumCover = binding.playerImage
                albumCoverCard = null
                binding.root
            }
            R.layout.fragment_album_cover_m3 -> {
                val binding = FragmentAlbumCoverM3Binding.inflate(inflater, container, false)
                albumCover = binding.playerImage
                albumCoverCard = null
                binding.root
            }
            R.layout.fragment_album_cover_peek -> {
                val binding = FragmentAlbumCoverPeekBinding.inflate(inflater, container, false)
                albumCover = binding.playerImage
                albumCoverCard = null
                binding.root
            }
            else -> {
                val binding = FragmentAlbumCoverBinding.inflate(inflater, container, false)
                albumCover = binding.playerImage
                albumCoverCard = null
                binding.root
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupImageStyle()
        loadAlbumCover()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        disposable?.dispose()
        disposable = null
        albumCover?.dispose()
        albumCover = null
        albumCoverCard = null
        colorReceiver = null
    }

    private fun setupImageStyle() {
        if (!nowPlayingScreen.supportsCustomCornerRadius)
            return

        val cornerRadius = Preferences.getNowPlayingImageCornerRadius(requireContext())
        when (val image = albumCover) {
            is ShapeableImageView -> image.setCornerRadius(cornerRadius.toFloat())
            else -> albumCoverCard?.setCornerRadius(cornerRadius.toFloat())
        }

        if (nowPlayingScreen.supportsSmallImage && Preferences.isSmallImage && albumCoverCard == null) {
            albumCover?.let { image ->
                image.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                    updateMarginsRelative(start = marginStart * 2, end = marginEnd * 2)
                }
            }
        }
    }

    private fun loadAlbumCover() {
        disposable?.dispose()
        disposable = albumCover?.songImage(song) {
            crossfade(false)
            allowHardware(false)
            memoryCacheKey("nowplaying:song:${song.id}")
            listener(
                onError = { request, result ->
                    context?.let {
                        setPalette(PaletteColor.errorColor(it))
                    }
                },
                onSuccess = { request, result ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        val color = withContext(Dispatchers.Default) {
                            context?.let { fragmentCtx ->
                                PaletteProcessor.getPaletteColor(fragmentCtx, result.image.toBitmap())
                            }
                        }
                        if (isActive && color != null) {
                            setPalette(color)
                        }
                    }
                }
            )
        }
    }

    private fun setPalette(color: PaletteColor) {
        this.color = color
        isColorReady = true
        if (colorReceiver != null) {
            colorReceiver!!.onColorReady(color, request)
            colorReceiver = null
        }
    }

    fun receivePalette(paletteReceiver: ColorReceiver, request: Int) {
        if (isColorReady) {
            paletteReceiver.onColorReady(color, request)
        } else {
            this.colorReceiver = paletteReceiver
            this.request = request
        }
    }

    interface ColorReceiver {
        fun onColorReady(color: PaletteColor, request: Int)
    }

    companion object {
        fun newInstance(song: Song) = ImageFragment().withArgs {
            putParcelable(EXTRA_SONG, song)
        }
    }
}