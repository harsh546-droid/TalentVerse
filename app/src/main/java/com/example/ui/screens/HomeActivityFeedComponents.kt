package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ActivityFeedItem
import com.example.data.model.ActivityFeedItemType
import com.example.data.model.CommunityArtworkItem
import com.example.data.model.CompetitionCategory
import com.example.data.model.MembershipTier
import com.example.data.model.PublicArtistProfile
import com.example.ui.components.CategoryBadge
import com.example.ui.components.PremiumAvatarFrame
import com.example.ui.components.PremiumMemberBadge
import com.example.ui.components.PremiumVisibilityCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.categoryAccentColor
import java.io.File

/**
 * Featured Artists & Premium Creator Highlights horizontal carousel on the Home screen.
 * Tapping any creator opens their public artist profile sheet.
 */
@Composable
fun HomeFeaturedArtistsSection(
    artists: List<PublicArtistProfile>,
    onInspectArtist: (PublicArtistProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    if (artists.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_featured_artists_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Featured Artists",
            subtitle = "Curated creators & Premium member spotlights",
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        LazyRow(
            modifier = Modifier.testTag("home_featured_artists_row"),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(artists, key = { it.id }) { artist ->
                FeaturedArtistCard(
                    artist = artist,
                    onClick = { onInspectArtist(artist) }
                )
            }
        }
    }
}

@Composable
private fun FeaturedArtistCard(
    artist: PublicArtistProfile,
    onClick: () -> Unit
) {
    val accent = categoryAccentColor(artist.primaryDiscipline)
    val isPremium = artist.membershipTier == MembershipTier.PREMIUM

    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PremiumAvatarFrame(
                    displayName = artist.displayName,
                    isPremium = isPremium,
                    accentColor = accent,
                    size = 44.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artist.username,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = artist.primaryDiscipline.shortTitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                if (isPremium) {
                    PremiumMemberBadge(compact = true)
                } else if (artist.isFeatured) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Featured",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = artist.featuredWorkTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${artist.winsCount} wins • ${artist.juryScore} pts • View Profile",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    if (isPremium) {
        PremiumVisibilityCard(
            modifier = Modifier
                .width(226.dp)
                .testTag("featured_artist_card_${artist.id}"),
            cornerRadius = 20.dp,
            onClick = onClick
        ) {
            content()
        }
    } else {
        Card(
            modifier = Modifier
                .width(226.dp)
                .testTag("featured_artist_card_${artist.id}")
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            content()
        }
    }
}

/**
 * Trending & Featured Artwork horizontal showcase on Home with single-like enforcement,
 * live like counts, activity timestamps, and tappable artist profiles.
 */
@Composable
fun HomeTrendingArtworkSection(
    artworks: List<CommunityArtworkItem>,
    likedArtworkIds: Set<String>,
    onLikeArtwork: (String) -> Unit,
    onInspectArtistById: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (artworks.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_trending_artwork_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Trending Artwork",
            subtitle = "Featured creations & recent community uploads",
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        LazyRow(
            modifier = Modifier.testTag("home_trending_artwork_row"),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(artworks, key = { it.id }) { artwork ->
                TrendingArtworkCard(
                    artwork = artwork,
                    isLiked = artwork.id in likedArtworkIds,
                    onLike = { onLikeArtwork(artwork.id) },
                    onArtistClick = { onInspectArtistById(artwork.artistId) }
                )
            }
        }
    }
}

@Composable
private fun TrendingArtworkCard(
    artwork: CommunityArtworkItem,
    isLiked: Boolean,
    onLike: () -> Unit,
    onArtistClick: () -> Unit
) {
    val isPremiumArtist = artwork.artistTier == MembershipTier.PREMIUM
    val cardBody: @Composable () -> Unit = {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
            ) {
                if (!artwork.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artwork.imageUrl,
                        contentDescription = artwork.title,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(id = artwork.imageRes),
                        error = painterResource(id = artwork.imageRes),
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (!artwork.localFilePath.isNullOrBlank() &&
                    !artwork.localFilePath.startsWith("http://") &&
                    !artwork.localFilePath.startsWith("https://")
                ) {
                    AsyncImage(
                        model = File(artwork.localFilePath),
                        contentDescription = artwork.title,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(id = artwork.imageRes),
                        error = painterResource(id = artwork.imageRes),
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = artwork.imageRes),
                        contentDescription = artwork.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x280B0D14), Color(0xC80B0D14))
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC0E111A)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (artwork.isFeatured) Icons.Rounded.Star else Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = Color(0xFFF5C76B),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (artwork.isFeatured) "Featured" else "Trending",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xB80E111A)
                    ) {
                        Text(
                            text = artwork.timestampLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE2E8F0),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = artwork.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                )
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onArtistClick)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${artwork.artistName} • ${artwork.artistUsername}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPremiumArtist) {
                        PremiumMemberBadge(compact = true)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = artwork.competitionTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isLiked) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (isLiked) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
                        } else {
                            null
                        },
                        modifier = Modifier
                            .testTag("like_artwork_button_${artwork.id}")
                            .clickable(enabled = !isLiked, onClick = onLike)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isLiked) "Artwork liked" else "Like ${artwork.title}",
                                tint = if (isLiked) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${artwork.likeCount}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isLiked) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.testTag("artwork_like_count_${artwork.id}")
                            )
                        }
                    }
                }
            }
        }
    }

    if (isPremiumArtist) {
        PremiumVisibilityCard(
            modifier = Modifier
                .width(262.dp)
                .testTag("trending_artwork_card_${artwork.id}"),
            cornerRadius = 20.dp
        ) {
            cardBody()
        }
    } else {
        Card(
            modifier = Modifier
                .width(262.dp)
                .testTag("trending_artwork_card_${artwork.id}"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            cardBody()
        }
    }
}

/**
 * Live Community Activity Feed stream on Home showing recently launched competitions,
 * announced winners, featured artists, trending artwork, recent creative uploads, and Premium highlights.
 */
@Composable
fun HomeActivityFeedSection(
    feedItems: List<ActivityFeedItem>,
    onFeedItemClick: (ActivityFeedItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (feedItems.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("home_activity_feed_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Community Activity Feed",
            subtitle = "Live launches, winners, uploads & Premium highlights"
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            feedItems.forEach { item ->
                ActivityFeedRowCard(
                    item = item,
                    onClick = { onFeedItemClick(item) }
                )
            }
        }
    }
}

@Composable
private fun ActivityFeedRowCard(
    item: ActivityFeedItem,
    onClick: () -> Unit
) {
    val accent = item.category?.let { categoryAccentColor(it) } ?: MaterialTheme.colorScheme.primary
    val icon: ImageVector = when (item.type) {
        ActivityFeedItemType.RECENT_COMPETITION -> Icons.Rounded.AutoAwesome
        ActivityFeedItemType.WINNER_ANNOUNCEMENT -> Icons.Rounded.EmojiEvents
        ActivityFeedItemType.FEATURED_ARTIST -> Icons.Rounded.Person
        ActivityFeedItemType.TRENDING_ARTWORK -> Icons.Rounded.Brush
        ActivityFeedItemType.RECENT_SUBMISSION -> Icons.Rounded.UploadFile
        ActivityFeedItemType.PREMIUM_HIGHLIGHT -> Icons.Rounded.WorkspacePremium
    }

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.16f)
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = item.badgeLabel,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = item.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (item.isPremiumHighlight) {
                        PremiumMemberBadge(compact = true)
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (item.isPremiumHighlight) {
        PremiumVisibilityCard(
            modifier = Modifier.testTag("activity_feed_item_${item.id}"),
            cornerRadius = 18.dp,
            onClick = onClick
        ) {
            rowContent()
        }
    } else {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activity_feed_item_${item.id}")
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            rowContent()
        }
    }
}

/**
 * Public Artist Profile modal bottom sheet opened when tapping any Featured Artist,
 * Artwork creator, or Activity Feed artist highlight.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PublicArtistProfileSheet(
    artist: PublicArtistProfile,
    onDismiss: () -> Unit,
    onExploreCategory: (CompetitionCategory) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = categoryAccentColor(artist.primaryDiscipline)
    val isPremium = artist.membershipTier == MembershipTier.PREMIUM

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("public_artist_profile_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val header: @Composable () -> Unit = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PremiumAvatarFrame(
                        displayName = artist.displayName,
                        isPremium = isPremium,
                        accentColor = accent,
                        size = 58.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = artist.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${artist.username} • ${artist.city}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isPremium) {
                                PremiumMemberBadge(compact = true)
                            }
                        }
                    }
                }
            }

            if (isPremium) {
                PremiumVisibilityCard(cornerRadius = 20.dp) { header() }
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) { header() }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(category = artist.primaryDiscipline)
                if (artist.isFeatured) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Featured Artist",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = artist.bio,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArtistMetricChip("Competitions", "${artist.competitionsEntered}", Modifier.weight(1f))
                ArtistMetricChip("Wins", "${artist.winsCount}", Modifier.weight(1f))
                ArtistMetricChip("Certificates", "${artist.certificatesCount}", Modifier.weight(1f))
                ArtistMetricChip("Score", "${artist.juryScore}", Modifier.weight(1f))
            }

            if (artist.creativeInterests.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    artist.creativeInterests.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column {
                    if (!artist.featuredWorkImageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = artist.featuredWorkImageUrl,
                            contentDescription = artist.featuredWorkTitle,
                            contentScale = ContentScale.Crop,
                            placeholder = painterResource(id = artist.featuredWorkImageRes),
                            error = painterResource(id = artist.featuredWorkImageRes),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = artist.featuredWorkImageRes),
                            contentDescription = artist.featuredWorkTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "SIGNATURE SHOWCASE",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Text(
                            text = artist.featuredWorkTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onExploreCategory(artist.primaryDiscipline)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Explore ${artist.primaryDiscipline.shortTitle} Competitions")
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ArtistMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
