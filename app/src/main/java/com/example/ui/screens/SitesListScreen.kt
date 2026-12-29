package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SiteStatus
import com.example.data.SortOrder
import com.example.data.TelecomOperator
import com.example.data.TelecomSiteEntity
import com.example.ui.SitesUiState
import com.example.ui.components.TelecomSiteCard
import com.example.ui.theme.LocalDarkTheme
import com.example.ui.theme.isEnglish
import com.example.ui.theme.tr

private fun resolveGlowColor(operator: TelecomOperator?, isDark: Boolean): Color {
    // Natural, true-to-brand tones — clearly visible yet realistic, never harsh neon
    return when (operator) {
        TelecomOperator.VODAFONE -> if (isDark) Color(0xFFE05E69) else Color(0xFFC43E4A)
        TelecomOperator.ORANGE -> if (isDark) Color(0xFFE68F40) else Color(0xFFCC7324)
        TelecomOperator.ETISALAT -> if (isDark) Color(0xFF3CB882) else Color(0xFF209464)
        TelecomOperator.WE -> if (isDark) Color(0xFF926CD4) else Color(0xFF7048B0)
        null -> if (isDark) Color(0xFF5A97D6) else Color(0xFF3F78B8)
    }
}

private fun resolvePillGlowColor(operator: TelecomOperator, isDark: Boolean): Color {
    return resolveGlowColor(operator, isDark)
}

@Composable
fun SitesListScreen(
    uiState: SitesUiState,
    onSearchChange: (String) -> Unit,
    onSelectOperator: (TelecomOperator?) -> Unit,
    onSelectGovernorate: (String?) -> Unit,
    onSelectStatus: (SiteStatus?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onSelectSortOrder: (SortOrder) -> Unit,
    onRequestNearestSort: () -> Unit,
    onClearFilters: () -> Unit,
    onOpenDetails: (TelecomSiteEntity) -> Unit,
    onOpenLocation: (TelecomSiteEntity) -> Unit,
    onDirections: (TelecomSiteEntity) -> Unit,
    onCallGuard: (String) -> Unit,
    onWhatsApp: (site: TelecomSiteEntity, phone: String, roleLabel: String) -> Unit = { _, _, _ -> },
    appLockEnabled: Boolean = false,
    onLockNow: () -> Unit = {},
    onToggleThemeQuick: () -> Unit = {},
    onToggleFavorite: (TelecomSiteEntity) -> Unit,
    onToggleRoute: (TelecomSiteEntity) -> Unit,
    onCopy: (TelecomSiteEntity) -> Unit,
    onShare: (TelecomSiteEntity) -> Unit,
    onEdit: (TelecomSiteEntity) -> Unit,
    onAddClick: () -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEn = isEnglish()
    val isDark = LocalDarkTheme.current

    val animatedGlow = resolveGlowColor(uiState.selectedOperator, isDark)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Ultra-fast flat header (zero shader / radial gradient overhead)
        val headerShape = RoundedCornerShape(18.dp)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            shape = headerShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.25.dp, animatedGlow.copy(alpha = if (isDark) 0.55f else 0.45f)),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(
                                    id = if (isDark) R.drawable.ic_brand_logo_dark else R.drawable.ic_brand_logo_light
                                ),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("header_app_logo")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (uiState.selectedOperator != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(animatedGlow)
                                        )
                                        Text(
                                            text = uiState.selectedOperator.displayName(isEn),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = animatedGlow,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            GhostIconAction(
                                glowColor = animatedGlow,
                                isDark = isDark,
                                onClick = onToggleThemeQuick,
                                modifier = Modifier.testTag("quick_theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = if (isDark) {
                                        tr("تفعيل الوضع الفاتح", "Switch to Light Mode")
                                    } else {
                                        tr("تفعيل الوضع الداكن", "Switch to Dark Mode")
                                    },
                                    tint = animatedGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (appLockEnabled) {
                                GhostIconAction(
                                    glowColor = animatedGlow,
                                    isDark = isDark,
                                    onClick = onLockNow,
                                    modifier = Modifier.testTag("quick_lock_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = tr("قفل التطبيق الآن", "Lock app now"),
                                        tint = animatedGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 2x2 Ghost Edge-Lit Operator Tiles (dim halo when unselected, brighter glow when active)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HeaderCountPill(
                                label = TelecomOperator.ETISALAT.displayName(isEn),
                                glowColor = resolvePillGlowColor(TelecomOperator.ETISALAT, isDark),
                                selected = uiState.selectedOperator == TelecomOperator.ETISALAT,
                                isDark = isDark,
                                modifier = Modifier.weight(1f).testTag("header_pill_etisalat"),
                                onClick = {
                                    onSelectOperator(
                                        if (uiState.selectedOperator == TelecomOperator.ETISALAT) null
                                        else TelecomOperator.ETISALAT
                                    )
                                }
                            )
                            HeaderCountPill(
                                label = TelecomOperator.VODAFONE.displayName(isEn),
                                glowColor = resolvePillGlowColor(TelecomOperator.VODAFONE, isDark),
                                selected = uiState.selectedOperator == TelecomOperator.VODAFONE,
                                isDark = isDark,
                                modifier = Modifier.weight(1f).testTag("header_pill_vodafone"),
                                onClick = {
                                    onSelectOperator(
                                        if (uiState.selectedOperator == TelecomOperator.VODAFONE) null
                                        else TelecomOperator.VODAFONE
                                    )
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HeaderCountPill(
                                label = TelecomOperator.ORANGE.displayName(isEn),
                                glowColor = resolvePillGlowColor(TelecomOperator.ORANGE, isDark),
                                selected = uiState.selectedOperator == TelecomOperator.ORANGE,
                                isDark = isDark,
                                modifier = Modifier.weight(1f).testTag("header_pill_orange"),
                                onClick = {
                                    onSelectOperator(
                                        if (uiState.selectedOperator == TelecomOperator.ORANGE) null
                                        else TelecomOperator.ORANGE
                                    )
                                }
                            )
                            HeaderCountPill(
                                label = TelecomOperator.WE.displayName(isEn),
                                glowColor = resolvePillGlowColor(TelecomOperator.WE, isDark),
                                selected = uiState.selectedOperator == TelecomOperator.WE,
                                isDark = isDark,
                                modifier = Modifier.weight(1f).testTag("header_pill_we"),
                                onClick = {
                                    onSelectOperator(
                                        if (uiState.selectedOperator == TelecomOperator.WE) null
                                        else TelecomOperator.WE
                                    )
                                }
                            )
                        }
                    }
                }
            }

        // Crisp Outlined Search Bar (focus border harmonizes smoothly with active glow color)
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("search_input"),
            placeholder = {
                Text(
                    text = tr(
                        "ابحث بالكود أو الاسم أو العنوان أو الوصف...",
                        "Search code, name, address, or description..."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchChange("") },
                        modifier = Modifier.testTag("clear_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.action_clear_search)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = animatedGlow,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        // Contextual banner when a Google Maps link or raw coordinates are pasted into search
        if (uiState.pastedSearchPoint != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
                    .testTag("pasted_coords_search_banner"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tr(
                                "تم اكتشاف إحداثيات — عرض أقرب المواقع حول النقطة",
                                "Coordinates detected — showing nearest sites"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    TextButton(onClick = { onSearchChange("") }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        }

        val hasOperatorAndSearch = uiState.selectedOperator != null && uiState.searchQuery.isNotBlank()
        val shouldShowSites = hasOperatorAndSearch ||
            uiState.pastedSearchPoint != null ||
            uiState.sortOrder == SortOrder.NEAREST

        // Nearest-only filter action row (clean, distraction-free home screen)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = uiState.sortOrder == SortOrder.NEAREST,
                onClick = onRequestNearestSort,
                label = { Text(tr("الأقرب لي", "Nearest")) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (uiState.sortOrder == SortOrder.NEAREST) animatedGlow
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = uiState.sortOrder == SortOrder.NEAREST,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = animatedGlow,
                    borderWidth = 1.dp,
                    selectedBorderWidth = 1.5.dp
                ),
                modifier = Modifier.testTag("filter_chip_nearest")
            )

            Spacer(modifier = Modifier.weight(1f))

            if (shouldShowSites) {
                val countLabel = if (uiState.hasMoreMatches) {
                    "${uiState.filteredSites.size}+"
                } else {
                    "${uiState.filteredSites.size}"
                }
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("sites_count_label")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (!shouldShowSites && !uiState.isLoading) {
            if (!uiState.hasAnySites) {
                EmptySitesState(
                    modifier = Modifier.weight(1f)
                )
            } else {
                IdleSearchPrompt(
                    selectedOperator = uiState.selectedOperator,
                    glowColor = animatedGlow,
                    isEn = isEn,
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (uiState.filteredSites.isEmpty() && !uiState.isLoading) {
            if (!uiState.hasAnySites) {
                EmptySitesState(
                    modifier = Modifier.weight(1f)
                )
            } else {
                EmptyFilterState(
                    onClearFilters = onClearFilters,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("sites_lazy_list"),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = uiState.filteredSites,
                    key = { it.id },
                    contentType = { "site" }
                ) { site ->
                    TelecomSiteCard(
                        site = site,
                        distanceMeters = uiState.distanceMap[site.id],
                        onOpenDetails = { onOpenDetails(site) },
                        onOpenLocation = { onOpenLocation(site) },
                        onDirections = { onDirections(site) },
                        onCallGuard = onCallGuard,
                        onWhatsApp = { phone, role -> onWhatsApp(site, phone, role) },
                        onToggleFavorite = { onToggleFavorite(site) },
                        onToggleRoute = { onToggleRoute(site) },
                        onCopy = { onCopy(site) },
                        onShare = { onShare(site) },
                        onEdit = { onEdit(site) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GhostIconAction(
    glowColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    // 48.dp touch target wrapping a sleek edge-lit translucent 36.dp icon frame
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(glowColor.copy(alpha = if (isDark) 0.09f else 0.07f))
                    .border(
                        width = 1.dp,
                        color = glowColor.copy(alpha = if (isDark) 0.46f else 0.40f),
                        shape = RoundedCornerShape(11.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                content()
            }
        }
    }
}

@Composable
private fun HeaderCountPill(
    label: String,
    glowColor: Color,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tileShape = RoundedCornerShape(12.dp)
    val borderAlpha = when {
        selected -> 0.82f
        else -> 0.32f
    }
    val fillAlpha = when {
        selected && isDark -> 0.18f
        selected -> 0.12f
        else -> 0.0f
    }

    // Ultra-fast flat 48.dp touch target wrapping crisp 36.dp operator pill
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = tileShape,
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(tileShape)
                .background(if (selected) glowColor.copy(alpha = fillAlpha) else MaterialTheme.colorScheme.background)
                .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = glowColor.copy(alpha = borderAlpha),
                    shape = tileShape
                )
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(glowColor.copy(alpha = if (selected) 1f else 0.72f))
            )
            Spacer(modifier = Modifier.size(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) glowColor else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IdleSearchPrompt(
    selectedOperator: TelecomOperator?,
    glowColor: Color,
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalDarkTheme.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.testTag("idle_search_prompt"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.55f else 0.82f),
            border = BorderStroke(1.dp, glowColor.copy(alpha = if (isDark) 0.30f else 0.25f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(glowColor.copy(alpha = if (isDark) 0.14f else 0.10f))
                        .border(1.dp, glowColor.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = glowColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = if (selectedOperator == null) {
                        tr("اختر الشركة ثم ابحث", "Select an operator & search")
                    } else {
                        tr(
                            "ابحث في مواقع ${selectedOperator.displayName(isEn)}",
                            "Search ${selectedOperator.displayName(isEn)} sites"
                        )
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (selectedOperator == null) {
                        tr(
                            "حدد شركة من الأعلى واكتب الكود أو الاسم أو العنوان أو الوصف",
                            "Pick an operator above, then type code, name, address, or description"
                        )
                    } else {
                        tr(
                            "اكتب أي حرف أو رقم بالكود أو الاسم أو العنوان أو الوصف",
                            "Type any letter or digit by code, name, address, or description"
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun EmptySitesState(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_sites_1798059267284),
                    contentDescription = stringResource(R.string.cd_empty_illustration),
                    modifier = Modifier
                        .size(180.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.empty_sites_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.empty_sites_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun EmptyFilterState(
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    modifier = Modifier.size(52.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.empty_filter_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.empty_filter_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = onClearFilters,
                    modifier = Modifier.testTag("clear_filters_button")
                ) {
                    Text(stringResource(R.string.action_clear_filters))
                }
            }
        }
    }
}
