package com.astronomyradar.app.ui.passport

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.ui.theme.nightVisionImageColorFilter

@Immutable
data class ObservationLogDraft(
    val targetId: String,
    val targetName: String,
    val targetCategory: String,
    val targetAltitudeDeg: Int?
)

private val EquipmentOptions = listOf("肉眼", "手機拍攝", "雙筒望遠鏡", "天文望遠鏡")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ObservationLogSheet(
    draft: ObservationLogDraft,
    locationName: String,
    cloudCoverPercent: Int?,
    moonIlluminationPercent: Int,
    onSave: (equipment: String, notes: String, photoUri: Uri?) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedEquipment by remember(draft.targetId) { mutableStateOf(EquipmentOptions.first()) }
    var notes by remember(draft.targetId) { mutableStateOf("") }
    var pickedPhotoUri by remember(draft.targetId) { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = if (ext.isDark) ext.surfaceElevated else MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RadarSpacing.MD)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.MD)
        ) {
            Column {
                Text(
                    text = "觀測打卡 · ${draft.targetName}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(RadarSpacing.XXS))
                Text(
                    text = "分類：${draft.targetCategory}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Auto-captured environment snapshot
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ext.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(RadarSpacing.SM),
                    verticalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
                ) {
                    Text(
                        text = "自動記錄天況快照",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val cloudText = cloudCoverPercent?.let { "雲量 $it%" } ?: "雲量未知"
                    val altText = draft.targetAltitudeDeg?.let { "目標仰角 $it°" } ?: "仰角未計"
                    Text(
                        text = "$locationName · $cloudText · 月相 $moonIlluminationPercent% · $altText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Equipment chips
            Column(verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                Text(
                    text = "使用器材",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS),
                    verticalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
                ) {
                    EquipmentOptions.forEach { option ->
                        FilterChip(
                            selected = selectedEquipment == option,
                            onClick = { selectedEquipment = option },
                            label = { Text(option) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("觀測筆記（見度、細節、心情）") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            // Photo picker
            if (pickedPhotoUri != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = pickedPhotoUri,
                        contentDescription = "已選取的觀測照片",
                        contentScale = ContentScale.Crop,
                        colorFilter = if (ext.isNightVision) nightVisionImageColorFilter() else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                    IconButton(
                        onClick = { pickedPhotoUri = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(RadarSpacing.XS)
                            .size(48.dp)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "移除照片",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(6.dp)
                            )
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(RadarSpacing.XS))
                    Text("附加相簿照片（選填，免權限）")
                }
            }

            Button(
                onClick = {
                    onSave(selectedEquipment, notes, pickedPhotoUri)
                },
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Rounded.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(RadarSpacing.XS))
                Text("儲存至觀測護照")
            }
        }
    }
}
