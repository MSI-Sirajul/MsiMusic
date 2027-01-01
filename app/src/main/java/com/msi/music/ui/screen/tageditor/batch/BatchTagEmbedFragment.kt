/*
 * Copyright (c) 2026 MSi Martínez Alvarado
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

package com.msi.music.ui.screen.tageditor.batch

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Process
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.msi.music.extensions.hasR
import com.msi.music.extensions.materialSharedAxis
import com.msi.music.ui.screen.library.LibraryViewModel
import com.msi.music.ui.theme.MSiMusicTheme
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf

class BatchTagEmbedFragment : Fragment() {

    private val arguments by navArgs<BatchTagEmbedFragmentArgs>()

    private val embedScope by lazy {
        BatchEmbedScope.fromArgs(
            scopeType = arguments.scopeType,
            scopeId = arguments.scopeId,
            scopePath = arguments.scopePath,
            scopeTitle = arguments.scopeTitle
        )
    }

    private val batchViewModel: BatchTagEmbedViewModel by viewModel {
        parametersOf(embedScope)
    }

    private val libraryViewModel: LibraryViewModel by activityViewModel()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            isTransitionGroup = true
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent {
                MSiMusicTheme {
                    val context = LocalContext.current
                    val writePermissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartIntentSenderForResult()
                    ) { result ->
                        if (result.resultCode == Activity.RESULT_OK) {
                            batchViewModel.onWritePermissionGranted()
                        } else {
                            batchViewModel.onWritePermissionDenied()
                        }
                    }

                    LaunchedEffect(batchViewModel) {
                        batchViewModel.writePermissionRequest.collect { uris ->
                            if (uris.isNotEmpty() && hasR()) {
                                val missing = uris.filterNot { uri ->
                                    context.checkUriPermission(
                                        uri,
                                        Process.myPid(),
                                        Process.myUid(),
                                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                    ) == PackageManager.PERMISSION_GRANTED
                                }
                                if (missing.isNotEmpty()) {
                                    val pendingIntent = MediaStore.createWriteRequest(
                                        context.contentResolver,
                                        missing
                                    )
                                    writePermissionLauncher.launch(
                                        IntentSenderRequest.Builder(pendingIntent).build()
                                    )
                                } else {
                                    batchViewModel.onWritePermissionGranted()
                                }
                            } else {
                                batchViewModel.onWritePermissionGranted()
                            }
                        }
                    }

                    BatchTagEmbedScreen(
                        onBackClick = { findNavController().navigateUp() },
                        viewModel = batchViewModel,
                        libraryViewModel = libraryViewModel
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        materialSharedAxis(view)
    }
}
