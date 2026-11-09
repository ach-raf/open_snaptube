package com.open.snaptube.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.open.snaptube.R
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.ui.components.OIcon
import com.open.snaptube.ui.components.TopBar
import com.open.snaptube.ui.theme.AppType
import com.open.snaptube.ui.theme.Tokens

/**
 * Full-screen grid of every published file of one gallery download (GalleryFilesRoute).
 * Tap opens that file, long-press shares it — the same single openFile/shareFile paths the
 * rows use, just pointed at a specific output. Pushed page: own TopBar, no tab bar.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun GalleryFilesScreen(
    downloadId: Long,
    onBack: () -> Unit,
    viewModel: DownloadsViewModel = viewModel(factory = DownloadsViewModel.Factory),
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val item = remember(downloads, downloadId) { downloads.firstOrNull { it.id == downloadId } }
    val files = item?.outputPaths ?: emptyList()
    val t = Tokens.t

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(t.bg),
    ) {
        TopBar(
            title = item?.title ?: stringResource(R.string.gallery_files_title),
            onBack = onBack,
        )
        if (files.isEmpty()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 120.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(t.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    OIcon(R.drawable.ic_os_photo, 32.dp, tint = t.accentText)
                }
                Text(
                    stringResource(R.string.gallery_files_empty),
                    style = AppType.body15,
                    color = t.text2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(files) { index, path ->
                    FileTile(
                        path = path,
                        position = index + 1,
                        fileMeta = remember(path) { viewModel.fileMeta(path) },
                        onOpen = { item?.let { viewModel.openFile(it, path) } },
                        onShare = { item?.let { viewModel.shareFile(it, path) } },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    stringResource(R.string.gallery_files_hint),
                    style = AppType.footnote12,
                    color = t.text3,
                )
            }
        }
    }
}

/**
 * One published file tile. Images render via Coil (photo glyph behind, so a broken/missing
 * file never shows as a bare grey box); videos can't be decoded by Coil here, so they get an
 * explicit play chip + file-name strip instead of a mystery dark tile. Tap = open, hold = share.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FileTile(
    path: String,
    position: Int,
    fileMeta: Pair<String?, String?>,
    onOpen: () -> Unit,
    onShare: () -> Unit,
) {
    val t = Tokens.t
    val (displayName, mime) = fileMeta
    // content:// uris carry no extension — decide video/image from mime, then the name
    val isVideo = mime?.startsWith("video") == true ||
        VIDEO_EXT_REGEX.containsMatchIn(displayName ?: path.substringBeforeLast('?'))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(t.fill)
            .combinedClickable(onClick = onOpen, onLongClick = onShare),
    ) {
        if (!isVideo) {
            OIcon(
                R.drawable.ic_os_photo,
                22.dp,
                tint = t.text3,
                modifier = Modifier.align(Alignment.Center),
            )
            AsyncImage(
                model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                    .data(path)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(t.scrim),
                    contentAlignment = Alignment.Center,
                ) {
                    OIcon(R.drawable.ic_os_play, 16.dp, tint = androidx.compose.ui.graphics.Color.White)
                }
            }
            Text(
                displayName ?: "",
                style = AppType.footnote12,
                color = androidx.compose.ui.graphics.Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(t.scrim)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
        Text(
            position.toString(),
            style = AppType.semibold12,
            color = androidx.compose.ui.graphics.Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(t.scrim)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

private val VIDEO_EXT_REGEX = Regex("""\.(mp4|mkv|webm|mov|m4v|avi|3gp)([?#].*)?$""", RegexOption.IGNORE_CASE)
