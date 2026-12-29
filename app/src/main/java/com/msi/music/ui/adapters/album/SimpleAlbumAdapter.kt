/*
 * Copyright (c) 2025 MSi Martínez Alvarado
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

package com.msi.music.ui.adapters.album

import androidx.fragment.app.FragmentActivity
import com.msi.music.R
import com.msi.music.data.model.Album
import com.msi.music.ui.IAlbumCallback

/**
 * @author MSi M. A. (Sirajul)
 */
class SimpleAlbumAdapter(
    activity: FragmentActivity,
    dataSet: List<Album>,
    itemLayoutRes: Int,
    callback: IAlbumCallback? = null
) : AlbumAdapter(activity, dataSet, itemLayoutRes, callback = callback) {

    override fun getAlbumText(holder: ViewHolder, album: Album): String? {
        return if (album.year > 0) {
            album.year.toString()
        } else {
            holder.itemView.resources.getString(R.string.unknown_year)
        }
    }
}