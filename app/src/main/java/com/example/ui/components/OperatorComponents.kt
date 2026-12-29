package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SiteStatus
import com.example.data.TelecomOperator
import com.example.data.TelecomSiteEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDarkTheme
import com.example.ui.theme.isEnglish
import com.example.ui.theme.tr
import com.example.util.LocationHelper

@Composable
fun TelecomOperator.containerColor(): Color {
    return if (LocalDarkTheme.current) containerDark else containerLight
}

@Composable
fun TelecomOperator.onContainerColor(): Color {
    return if (LocalDarkTheme.current) onContainerDark else onContainerLight
}

@Composable
fun OperatorBadgePill(
    operator: TelecomOperator,
    modifier: Modifier = Modifier
) {
    val bg = operator.containerColor()
    val fg = operator.onContainerColor()
    val isEn = isEnglish()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, operator.brandColor.copy(alpha = 0.25f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(operator.brandColor)
        )
        Text(
            text = operator.displayName(isEn),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun StatusBadgePill(
    status: SiteStatus,
    modifier: Modifier = Modifier
) {
    val isEn = isEnglish()
    Surface(
        modifier = modifier,
        color = status.badgeColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(status.badgeColor)
            )
            Text(
                text = status.displayLabel(isEn),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = status.badgeColor
            )
        }
    }
}

@Composable
fun TelecomSiteCard(
    site: TelecomSiteEntity,
    distanceMeters: Double? = null,
    onOpenDetails: () -> Unit,
    onOpenLocation: () -> Unit,
    onDirections: () -> Unit,
    onCallGuard: (String) -> Unit,
    onWhatsApp: (phone: String, roleLabel: String) -> Unit = { _, _ -> },
    onToggleFavorite: () -> Unit = {},
    onToggleRoute: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val operator = site.operatorEnum
    val isEn = isEnglish()
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("site_card_${site.id}")
            .clickable { onOpenDetails() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        val accentColor = operator.brandColor
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(color = accentColor, size = Size(4.dp.toPx(), size.height))
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 15.dp, end = 11.dp, top = 8.dp, bottom = 7.dp)
            ) {
                    // Top Row: Operator + Code + Status (reserve end space for overlaid menu button)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 36.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OperatorBadgePill(operator = operator)

                        if (site.siteCode.isNotBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(7.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = site.siteCode,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.2.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (site.statusEnum != SiteStatus.ACTIVE) {
                            Spacer(modifier = Modifier.width(6.dp))
                            StatusBadgePill(status = site.statusEnum)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Site Name
                    Text(
                        text = site.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Location line
                    val subtitle = remember(site.id, site.governorate, site.area, site.siteType, isEn) {
                        buildString {
                            if (site.governorate.isNotBlank()) append(site.governorate)
                            if (site.area.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(site.area)
                            }
                            val typeLabel = site.siteTypeEnum.displayLabel(isEn)
                            if (typeLabel.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(typeLabel)
                            }
                        }
                    }

                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(1.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CellTower,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Distance + Coordinates + Photo indicator row
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (distanceMeters != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(7.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NearMe,
                                        contentDescription = null,
                                        modifier = Modifier.size(11.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = LocationHelper.formatDistance(distanceMeters, isEn),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        if (site.hasCoordinates) {
                            val coordText = remember(site.latitude, site.longitude) {
                                site.formattedCoordinates()
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = coordText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (site.mapsUrl.isNotBlank()) {
                            Text(
                                text = tr("رابط خريطة مباشر", "Direct map link"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        val photoCount = if (site.photoPaths.isEmpty()) 0 else remember(site.photoPaths) { site.photoList.size }
                        if (photoCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = photoCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Compact Instant Action Buttons (48.dp touch targets with sleek 38.dp visual pills)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onOpenLocation,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("open_location_btn_${site.id}"),
                            shape = RoundedCornerShape(11.dp),
                            color = Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(operator.brandColor)
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.action_open_location),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            onClick = onDirections,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("directions_btn_${site.id}"),
                            shape = RoundedCornerShape(11.dp),
                            color = Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(11.dp))
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Directions,
                                    contentDescription = stringResource(R.string.action_directions),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_directions),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }

                        // SOC (Vodafone/Orange/WE) is direct call. Retention uses WhatsApp.
                        val primaryCallPhone = when (operator) {
                            TelecomOperator.ETISALAT -> site.guardPhone
                            TelecomOperator.VODAFONE, TelecomOperator.ORANGE, TelecomOperator.WE -> site.socPhone
                        }
                        val callDescription = when (operator) {
                            TelecomOperator.ETISALAT -> tr("اتصال بالحارس", "Call Guard")
                            TelecomOperator.VODAFONE, TelecomOperator.ORANGE, TelecomOperator.WE -> tr("اتصال بالسوك", "Call SOC")
                        }
                        if (primaryCallPhone.isNotBlank()) {
                            Surface(
                                onClick = { onCallGuard(primaryCallPhone) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("call_guard_btn_${site.id}"),
                                shape = RoundedCornerShape(11.dp),
                                color = Color.Transparent
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = callDescription,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (site.retentionPhone.isNotBlank()) {
                            Surface(
                                onClick = { onWhatsApp(site.retentionPhone, if (isEn) "Retention" else "الريتنشن") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("whatsapp_retention_btn_${site.id}"),
                                shape = RoundedCornerShape(11.dp),
                                color = Color.Transparent
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Color(0xFF1FA855)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Chat,
                                        contentDescription = tr("واتساب الريتنشن", "Retention WhatsApp"),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                }
            }

            // Overlaid 48.dp More Menu Button pinned cleanly at top-end corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
            ) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("more_btn_${site.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (menuExpanded) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(tr("عرض التفاصيل والزيارات", "View Details & Visits")) },
                            leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenDetails()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (site.inTodayRoute) tr("إزالة من قائمة اليوم", "Remove from Today")
                                    else tr("إضافة لقائمة اليوم", "Add to Today's Route")
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.PlaylistAddCheck, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onToggleRoute()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_copy_coords)) },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onCopy()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_share)) },
                            leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onShare()
                            }
                        )
                    }
                }
            }
        }
    }
}
