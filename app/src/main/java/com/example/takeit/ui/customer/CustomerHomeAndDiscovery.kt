package com.example.takeit.ui.customer

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.takeit.model.*
import com.example.takeit.theme.*
import com.example.takeit.ui.components.TakeIt3DBackdrop
import com.example.takeit.ui.components.TakeIt3DButton
import com.example.takeit.ui.components.TakeIt3DCard
import com.example.takeit.ui.components.TakeIt3DHeroBanner
import com.example.takeit.ui.components.TakeIt3DIconOrb
import com.example.takeit.ui.components.darken3D
import com.example.takeit.ui.components.lighten3D
import com.example.takeit.viewmodel.TakeItUiState
import kotlinx.coroutines.delay

@Composable
fun FoodPhoto(
    imageUrl: String,
    fallbackKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val safeUrl = remember(imageUrl) {
        val trimmed = imageUrl.trim()
        when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            else -> ""
        }
    }
    if (safeUrl.isNotEmpty()) {
        AsyncImage(
            model = safeUrl,
            contentDescription = contentDescription,
            placeholder = painterResource(resolveFoodDrawable(fallbackKey)),
            error = painterResource(resolveFoodDrawable(fallbackKey)),
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(resolveFoodDrawable(fallbackKey)),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@Composable
fun VegMarkIcon(isVeg: Boolean, modifier: Modifier = Modifier) {
    val color = if (isVeg) SamosaChutney else SamosaCrimson
    Box(
        modifier = modifier
            .size(16.dp)
            .border(1.5.dp, color, RoundedCornerShape(4.dp))
            .padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun CustomerHomeTab(
    uiState: TakeItUiState,
    onSearchChange: (String) -> Unit,
    onOpenRestaurants: (String) -> Unit,
    onOpenRestaurantDetail: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenAddresses: () -> Unit,
    onOpenCart: () -> Unit,
    onOpenTrackOrder: (String) -> Unit,
    onOpenOffersTab: () -> Unit,
    onOpenRestaurantTab: () -> Unit = {},
    onRefreshSync: () -> Unit = {},
    onOpenNotifications: () -> Unit = {}
) {
    val activeOrder = remember(uiState.myOrders) {
        uiState.myOrders.firstOrNull { it.status !in listOf("DELIVERED", "CANCELLED", "REFUNDED") }
    }
    val filteredRestaurants = remember(uiState.restaurants, uiState.searchQuery) {
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isBlank()) uiState.restaurants
        else uiState.restaurants.filter {
            it.name.lowercase().contains(q) || it.cuisine.lowercase().contains(q) || it.category.lowercase().contains(q)
        }
    }

    val dynamicCategories = remember(uiState.categories) {
        val active = uiState.categories.filter { it.activeFlag }.sortedBy { it.sortOrder }
        if (active.isNotEmpty()) {
            active.map { cat ->
                FoodCategoryItem(
                    name = cat.name,
                    emoji = cat.emoji,
                    fallbackDrawable = resolveFoodDrawable(cat.name),
                    imageUrl = cat.imageUrl
                )
            }
        } else {
            TakeItFoodCategories.filter { it.name != "All" }
        }
    }

    val bannerSlides = remember(uiState.heroBanners, uiState.config) {
        val uploaded = uiState.heroBanners.filter { it.activeFlag }.sortedBy { it.sortOrder }
        if (uploaded.isNotEmpty()) {
            uploaded
        } else {
            listOf(
                HeroBannerSlide(
                    id = "builtin_samosa",
                    title = uiState.config.heroBannerTitle.ifBlank { "Samosa Party Special" },
                    subtitle = uiState.config.heroBannerSubtitle.ifBlank { "Flat 50% OFF on Crispy Samosas & Chai" },
                    promoCode = uiState.config.heroBannerCode,
                    imageUrl = "builtin://samosa"
                ),
                HeroBannerSlide(
                    id = "builtin_welcome",
                    title = "Hot Samosas & Kulhad Chai",
                    subtitle = "Top kitchens in ${uiState.config.cityName} • Live GPS tracking",
                    promoCode = "",
                    imageUrl = "builtin://welcome"
                ),
                HeroBannerSlide(
                    id = "builtin_night",
                    title = uiState.config.lateNightTitle.ifBlank { "Midnight Samosa & Chai?" },
                    subtitle = uiState.config.lateNightSubtitle.ifBlank { "Piping hot snacks & meals till 3 AM" },
                    promoCode = "",
                    imageUrl = "builtin://feast"
                )
            )
        }
    }

    val pagerState = rememberPagerState(pageCount = { bannerSlides.size })
    LaunchedEffect(bannerSlides.size) {
        while (bannerSlides.size > 1) {
            delay(3000L)
            val next = (pagerState.currentPage + 1) % bannerSlides.size
            pagerState.animateScrollToPage(next)
        }
    }

    TakeIt3DBackdrop(
        accentPrimary = SamosaCrimson,
        accentSecondary = SamosaSaffron,
        baseColor = SamosaCream
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Samosa Party Signature Tandoori-Maroon Curved Header
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Saffron 3D bottom lip
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(y = 5.dp)
                            .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                            .background(SamosaSaffron.darken3D(0.28f))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                            .background(Brush.linearGradient(listOf(SamosaMaroon, SamosaCrimson)))
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenAddresses() }
                                    .padding(vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .shadow(8.dp, CircleShape, ambientColor = SamosaSaffron, spotColor = SamosaSaffron)
                                        .clip(CircleShape)
                                        .background(SamosaSaffron)
                                        .padding(2.dp)
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.img_samosa_party_icon),
                                        contentDescription = "Samosa Party Logo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "SAMOSA PARTY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SamosaSaffron,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.sp
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.LocationOn, null, tint = SamosaSaffron, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = uiState.profile.activeAddressLabel.ifBlank { uiState.config.cityName },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = uiState.profile.activeAddressLine.ifBlank { "Tap to autofetch or set address" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SamosaTurmeric.copy(alpha = 0.88f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box {
                                    TakeIt3DIconOrb(
                                        icon = Icons.Rounded.NotificationsActive,
                                        containerColor = SamosaSaffron,
                                        depthColor = SamosaSaffron.darken3D(0.38f),
                                        iconTint = SamosaEspresso,
                                        size = 38.dp,
                                        contentDescription = "Notifications",
                                        onClick = onOpenNotifications,
                                        modifier = Modifier.testTag("home_notifications_bell_button")
                                    )
                                    if (uiState.unreadNotificationCount > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = SamosaCrimson,
                                            border = BorderStroke(1.5.dp, Color.White),
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        ) {
                                            Text(
                                                "${uiState.unreadNotificationCount.coerceAtMost(99)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Box {
                                    TakeIt3DIconOrb(
                                        icon = Icons.Rounded.ShoppingBag,
                                        containerColor = SamosaCard,
                                        depthColor = SamosaCardDepth,
                                        iconTint = SamosaMaroon,
                                        size = 38.dp,
                                        contentDescription = "Cart",
                                        onClick = onOpenCart,
                                        modifier = Modifier.testTag("home_cart_button")
                                    )
                                    if (uiState.cartItemCount > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = SamosaSaffron,
                                            border = BorderStroke(1.5.dp, SamosaMaroon),
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        ) {
                                            Text(
                                                "${uiState.cartItemCount}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SamosaEspresso,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Pill Search Bar inside Maroon Header
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SamosaCard,
                            border = BorderStroke(1.dp, SamosaSaffron.copy(alpha = 0.5f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Search, "Search", tint = SamosaCrimson, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (uiState.searchQuery.isEmpty()) {
                                        Text(
                                            "Search samosas, chai, pizza, biryani...",
                                            color = SamosaCocoa,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = uiState.searchQuery,
                                        onValueChange = onSearchChange,
                                        singleLine = true,
                                        textStyle = TextStyle(color = SamosaEspresso, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                        cursorBrush = SolidColor(SamosaCrimson),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("home_search_input")
                                    )
                                }
                                if (uiState.searchQuery.isNotBlank()) {
                                    IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.Close, "Clear", tint = SamosaCocoa, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!uiState.cloudSyncError.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFFFFF1F2),
                        border = BorderStroke(1.2.dp, SamosaCrimson.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("customer_cloud_sync_error_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.CloudOff, contentDescription = "Cloud Sync Issue", tint = SamosaCrimson, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "Cloud Sync Issue (${uiState.firebaseProjectId})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SamosaMaroon
                                )
                            }
                            Text(
                                text = uiState.cloudSyncError,
                                style = MaterialTheme.typography.bodySmall,
                                color = SamosaEspresso
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                FilledTonalButton(
                                    onClick = onRefreshSync,
                                    enabled = !uiState.isCheckingCloudSync,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = SamosaCrimson,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("customer_retry_sync_btn")
                                ) {
                                    if (uiState.isCheckingCloudSync) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text("Retry Sync", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Admin-Controlled 3-Second Auto-Rotating Samosa Party Hero Carousel
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TakeIt3DHeroBanner(
                        borderColor = SamosaSaffron.copy(alpha = 0.75f),
                        depthColor = SamosaMaroon,
                        cornerRadius = 26.dp,
                        depth = 5.dp,
                        tiltAmplitude = 1.8f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp)
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val slide = bannerSlides[page]
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable {
                                        if (slide.restaurantId.isNotBlank()) {
                                            onOpenRestaurantDetail(slide.restaurantId)
                                        } else {
                                            onOpenRestaurants("All")
                                        }
                                    }
                            ) {
                                when (slide.imageUrl) {
                                    "builtin://welcome" -> Image(
                                        painter = painterResource(R.drawable.img_samosa_party_welcome),
                                        contentDescription = slide.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    "builtin://feast" -> Image(
                                        painter = painterResource(R.drawable.img_food_feast_1795421416008),
                                        contentDescription = slide.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    "builtin://pizza" -> Image(
                                        painter = painterResource(R.drawable.img_takeit_pizza_offer_1795427326877),
                                        contentDescription = slide.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    "builtin://samosa", "" -> Image(
                                        painter = painterResource(R.drawable.img_samosa_party_hero),
                                        contentDescription = slide.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    else -> FoodPhoto(
                                        imageUrl = slide.imageUrl,
                                        fallbackKey = slide.title,
                                        contentDescription = slide.title,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    SamosaEspresso.copy(alpha = 0.82f),
                                                    SamosaMaroon.copy(alpha = 0.42f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth(0.76f)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (slide.promoCode.isNotBlank()) {
                                        Surface(shape = RoundedCornerShape(50), color = SamosaSaffron) {
                                            Text(
                                                "CODE: ${slide.promoCode}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SamosaEspresso,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = slide.title.ifBlank { "Samosa Party Deal" },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (slide.subtitle.isNotBlank()) {
                                        Text(
                                            text = slide.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SamosaTurmeric,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(50), color = SamosaCard) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Order Now", style = MaterialTheme.typography.labelSmall, color = SamosaCrimson, fontWeight = FontWeight.ExtraBold)
                                            Spacer(Modifier.width(4.dp))
                                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = SamosaCrimson, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                        }

                        if (bannerSlides.size > 1) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                bannerSlides.indices.forEach { idx ->
                                    val active = idx == pagerState.currentPage
                                    Box(
                                        modifier = Modifier
                                            .height(6.dp)
                                            .width(if (active) 18.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(if (active) SamosaSaffron else Color.White.copy(alpha = 0.55f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live Announcement Pill (compact)
            if (uiState.config.announcementText.isNotBlank()) {
                item {
                    TakeIt3DCard(
                        containerColor = SamosaTurmeric,
                        depthColor = SamosaSaffron.darken3D(0.32f),
                        borderColor = SamosaSaffron,
                        cornerRadius = 14.dp,
                        depth = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Campaign, null, tint = SamosaCrimson, modifier = Modifier.size(18.dp))
                            Text(
                                uiState.config.announcementText,
                                style = MaterialTheme.typography.labelMedium,
                                color = SamosaEspresso,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Live Active Order Banner
            if (activeOrder != null) {
                item {
                    TakeIt3DCard(
                        containerColor = SamosaChutney,
                        depthColor = SamosaChutney.darken3D(0.42f),
                        borderColor = SamosaChutney.lighten3D(0.35f),
                        cornerRadius = 18.dp,
                        depth = 4.dp,
                        onClick = { onOpenTrackOrder(activeOrder.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("active_order_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                TakeIt3DIconOrb(
                                    icon = Icons.Rounded.DeliveryDining,
                                    containerColor = SamosaCard,
                                    depthColor = SamosaChutneySoft,
                                    iconTint = SamosaChutney,
                                    size = 38.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "Live Order • ${activeOrder.status.replace("_", " ")}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        "${activeOrder.restaurantName} • ETA ${activeOrder.etaMinutes} min",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.92f)
                                    )
                                }
                            }
                            Surface(shape = RoundedCornerShape(50), color = SamosaCard, shadowElevation = 4.dp) {
                                Text(
                                    "Track →",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SamosaChutney,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Strictly Single-Line Dynamic Samosa Party Squircle Category Strip
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Party Cravings & Flavors",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = SamosaEspresso,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(dynamicCategories, key = { it.name }) { cat ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenRestaurants(cat.name) }
                                    .padding(vertical = 2.dp)
                            ) {
                                Box(modifier = Modifier.size(58.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .offset(y = 3.dp)
                                            .shadow(5.dp, RoundedCornerShape(18.dp), clip = false)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(SamosaSaffron.darken3D(0.28f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(SamosaCard)
                                            .border(2.dp, SamosaSaffron.copy(alpha = 0.7f), RoundedCornerShape(18.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (cat.imageUrl.startsWith("https://")) {
                                            FoodPhoto(
                                                imageUrl = cat.imageUrl,
                                                fallbackKey = cat.name,
                                                contentDescription = cat.name,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Image(
                                                painter = painterResource(cat.fallbackDrawable),
                                                contentDescription = cat.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SamosaEspresso,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Top Kitchens Section Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Party Favorites 🔥",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = SamosaEspresso
                    )
                    TextButton(
                        onClick = onOpenRestaurantTab,
                        modifier = Modifier.testTag("home_top_restaurants_see_all")
                    ) {
                        Text("See All →", color = SamosaCrimson, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            if (filteredRestaurants.isEmpty()) {
                item {
                    TakeIt3DCard(
                        containerColor = SamosaCard,
                        depthColor = SamosaCardDepth,
                        borderColor = SamosaBorderWarm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.RestaurantMenu, null, tint = SamosaCrimson, modifier = Modifier.size(44.dp))
                            Text("No kitchens live yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = SamosaEspresso)
                            Text(
                                "Admin can add live kitchens & samosa combos from the Admin Panel.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SamosaCocoa
                            )
                        }
                    }
                }
            } else {
                // Horizontal 3D Compact Kitchen Cards
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredRestaurants.take(6), key = { "top_${it.id}" }) { r ->
                            CompactRestaurantCard(
                                restaurant = r,
                                onClick = { onOpenRestaurantDetail(r.id) }
                            )
                        }
                    }
                }

                item {
                    Text(
                        "All Kitchens Near You",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = SamosaEspresso,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Vertical Full-Width 3D Kitchen Cards
                items(filteredRestaurants, key = { it.id }) { r ->
                    FullRestaurantCard(
                        restaurant = r,
                        isFavorite = uiState.profile.favoriteRestaurantIds.contains(r.id),
                        onToggleFavorite = { onToggleFavorite(r.id) },
                        onClick = { onOpenRestaurantDetail(r.id) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactRestaurantCard(
    restaurant: Restaurant,
    onClick: () -> Unit
) {
    TakeIt3DCard(
        containerColor = SamosaCard,
        depthColor = SamosaCardDepth,
        borderColor = SamosaBorderWarm,
        cornerRadius = 22.dp,
        depth = 5.dp,
        shadowElevation = 8.dp,
        onClick = onClick,
        modifier = Modifier.width(184.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
            ) {
                FoodPhoto(
                    imageUrl = restaurant.imageUrl,
                    fallbackKey = "${restaurant.category} ${restaurant.name}",
                    contentDescription = restaurant.name,
                    modifier = Modifier.fillMaxSize()
                )
                if (restaurant.offerTag.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(bottomStart = 12.dp),
                        color = SamosaCrimson,
                        shadowElevation = 4.dp,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text(
                            restaurant.offerTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (!restaurant.openFlag) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("CLOSED", color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Column(modifier = Modifier.padding(11.dp)) {
                Text(
                    restaurant.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = SamosaEspresso,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Star, null, tint = SamosaSaffron, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "${restaurant.rating} (${restaurant.ratingCount})",
                        style = MaterialTheme.typography.labelSmall,
                        color = SamosaEspresso,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "${restaurant.deliveryTime} • ₹${restaurant.priceForTwo} for two",
                    style = MaterialTheme.typography.labelSmall,
                    color = SamosaCocoa,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun FullRestaurantCard(
    restaurant: Restaurant,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TakeIt3DCard(
        containerColor = SamosaCard,
        depthColor = SamosaCardDepth,
        borderColor = SamosaBorderWarm,
        cornerRadius = 24.dp,
        depth = 6.dp,
        shadowElevation = 10.dp,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("restaurant_card_${restaurant.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                FoodPhoto(
                    imageUrl = restaurant.imageUrl,
                    fallbackKey = "${restaurant.category} ${restaurant.name}",
                    contentDescription = restaurant.name,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)))
                        )
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SamosaCard.copy(alpha = 0.94f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Timer, null, tint = SamosaCrimson, modifier = Modifier.size(13.dp))
                        Text(
                            restaurant.deliveryTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = SamosaEspresso,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                TakeIt3DIconOrb(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    containerColor = SamosaCard.copy(alpha = 0.95f),
                    depthColor = SamosaCardDepth,
                    iconTint = if (isFavorite) SamosaCrimson else SamosaEspresso,
                    size = 38.dp,
                    contentDescription = "Favorite",
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                )
                if (restaurant.offerTag.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SamosaChutney,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Text(
                            restaurant.offerTag,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                if (!restaurant.openFlag) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.58f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = RoundedCornerShape(50), color = SamosaCrimson) {
                            Text(
                                "CURRENTLY CLOSED",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
            Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(
                            restaurant.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = SamosaEspresso,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (restaurant.verifiedFlag) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.Verified, null, tint = Color(0xFF2563EB), modifier = Modifier.size(16.dp))
                        }
                    }
                    Surface(shape = RoundedCornerShape(9.dp), color = SamosaChutney, shadowElevation = 2.dp) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${restaurant.rating}", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                            Icon(Icons.Rounded.Star, null, tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                }
                Text(
                    restaurant.cuisine,
                    style = MaterialTheme.typography.bodySmall,
                    color = SamosaCocoa,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "₹${restaurant.priceForTwo} for two • ${restaurant.category}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SamosaEspresso,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (restaurant.pureVegFlag) {
                            Surface(shape = RoundedCornerShape(6.dp), color = SamosaChutneySoft) {
                                Text("Pure Veg", style = MaterialTheme.typography.labelSmall, color = SamosaChutney, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        if (restaurant.freeDeliveryFlag) {
                            Surface(shape = RoundedCornerShape(6.dp), color = SamosaTurmeric) {
                                Text("Free Delivery", style = MaterialTheme.typography.labelSmall, color = SamosaMaroon, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantsListScreen(
    initialCategory: String,
    uiState: TakeItUiState,
    onBack: () -> Unit,
    onOpenRestaurantDetail: (String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var pureVegOnly by remember { mutableStateOf(false) }
    var highRatingOnly by remember { mutableStateOf(false) }
    var offersOnly by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(uiState.restaurants, selectedCategory, pureVegOnly, highRatingOnly, offersOnly, search) {
        uiState.restaurants.filter { r ->
            val catOk = selectedCategory == "All" || r.category.equals(selectedCategory, ignoreCase = true) || r.cuisine.contains(selectedCategory, ignoreCase = true)
            val vegOk = !pureVegOnly || r.pureVegFlag
            val ratOk = !highRatingOnly || r.rating >= 4.4
            val offOk = !offersOnly || r.offerTag.isNotBlank()
            val qOk = search.isBlank() || r.name.contains(search, ignoreCase = true) || r.cuisine.contains(search, ignoreCase = true)
            catOk && vegOk && ratOk && offOk && qOk
        }
    }

    val chipCategories = remember(uiState.categories) {
        val dyn = uiState.categories.filter { it.activeFlag }.sortedBy { it.sortOrder }.map { it.name }
        if (dyn.isNotEmpty()) listOf("All") + dyn else TakeItFoodCategories.map { it.name }
    }

    Scaffold(
        containerColor = SamosaCream,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (selectedCategory == "All") "Kitchens" else "$selectedCategory Kitchens",
                        fontWeight = FontWeight.ExtraBold,
                        color = SamosaEspresso
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = SamosaEspresso)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SamosaCard)
            )
        }
    ) { padding ->
        TakeIt3DBackdrop(SamosaCrimson, SamosaSaffron, baseColor = SamosaCream) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Filter kitchens or dishes...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = SamosaCrimson) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SamosaCard,
                            unfocusedContainerColor = SamosaCard
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = highRatingOnly,
                                onClick = { highRatingOnly = !highRatingOnly },
                                label = { Text("Ratings 4.4+") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = offersOnly,
                                onClick = { offersOnly = !offersOnly },
                                label = { Text("Offers") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = pureVegOnly,
                                onClick = { pureVegOnly = !pureVegOnly },
                                label = { Text("Pure Veg") }
                            )
                        }
                        items(chipCategories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No restaurants match these filters.", color = TakeItMuted)
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { r ->
                        FullRestaurantCard(
                            restaurant = r,
                            isFavorite = uiState.profile.favoriteRestaurantIds.contains(r.id),
                            onToggleFavorite = { onToggleFavorite(r.id) },
                            onClick = { onOpenRestaurantDetail(r.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RestaurantDetailScreen(
    restaurantId: String,
    uiState: TakeItUiState,
    onBack: () -> Unit,
    onAddToCart: (MenuItem) -> Unit,
    onUpdateCartQty: (String, Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenCart: () -> Unit
) {
    val restaurant = uiState.restaurants.firstOrNull { it.id == restaurantId }
    val dishes = remember(uiState.menuItems, restaurantId) {
        uiState.menuItems.filter { it.restaurantId == restaurantId }
    }
    val restReviews = remember(uiState.reviews, restaurantId) {
        uiState.reviews.filter { it.restaurantId == restaurantId }
    }
    var selectedSectionTab by remember { mutableIntStateOf(0) } // 0=Menu, 1=Reviews, 2=About
    var vegOnly by remember { mutableStateOf(false) }

    if (restaurant == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Restaurant not found", fontWeight = FontWeight.Bold)
                TextButton(onClick = onBack) { Text("Go Back") }
            }
        }
        return
    }

    val isFav = uiState.profile.favoriteRestaurantIds.contains(restaurant.id)

    TakeIt3DBackdrop(
        accentPrimary = SamosaCrimson,
        accentSecondary = SamosaSaffron,
        baseColor = SamosaCream
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 116.dp)
        ) {
            // Full-bleed Hero + 3D Overlapping Kitchen Sheet
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    FoodPhoto(
                        imageUrl = restaurant.imageUrl,
                        fallbackKey = "${restaurant.category} ${restaurant.name}",
                        contentDescription = restaurant.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(235.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(235.dp)
                            .background(Brush.verticalGradient(listOf(SamosaMaroon.copy(alpha = 0.55f), Color.Transparent, Color.Black.copy(alpha = 0.35f))))
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TakeIt3DIconOrb(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            containerColor = SamosaCard,
                            depthColor = SamosaCardDepth,
                            iconTint = SamosaEspresso,
                            size = 44.dp,
                            contentDescription = "Back",
                            onClick = onBack
                        )
                        TakeIt3DIconOrb(
                            icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            containerColor = SamosaCard,
                            depthColor = SamosaCardDepth,
                            iconTint = if (isFav) SamosaCrimson else SamosaEspresso,
                            size = 44.dp,
                            contentDescription = "Favorite",
                            onClick = { onToggleFavorite(restaurant.id) }
                        )
                    }

                    TakeIt3DCard(
                        containerColor = SamosaCard,
                        depthColor = SamosaCardDepth,
                        borderColor = SamosaBorderWarm,
                        cornerRadius = 28.dp,
                        depth = 5.dp,
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 198.dp, start = 12.dp, end = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    restaurant.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SamosaEspresso
                                )
                                if (restaurant.verifiedFlag) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Rounded.Verified, "Verified", tint = Color(0xFF2563EB), modifier = Modifier.size(20.dp))
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Star, null, tint = SamosaSaffron, modifier = Modifier.size(18.dp))
                                Text(
                                    "${restaurant.rating} (${restaurant.ratingCount} ratings)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SamosaEspresso
                                )
                                Text("• ${restaurant.deliveryTime} • ₹${restaurant.priceForTwo} for two", style = MaterialTheme.typography.bodySmall, color = SamosaCocoa)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (restaurant.pureVegFlag) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = SamosaChutneySoft) {
                                        Text("Pure Veg", style = MaterialTheme.typography.labelSmall, color = SamosaChutney, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                                if (restaurant.freeDeliveryFlag) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = SamosaTurmeric) {
                                        Text("Free Delivery", style = MaterialTheme.typography.labelSmall, color = SamosaMaroon, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                                if (!restaurant.openFlag) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFEE2E2)) {
                                        Text("Closed Right Now", style = MaterialTheme.typography.labelSmall, color = SamosaCrimson, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                            }

                            TabRow(
                                selectedTabIndex = selectedSectionTab,
                                containerColor = SamosaCard,
                                contentColor = SamosaCrimson
                            ) {
                                listOf("Menu (${dishes.size})", "Reviews (${restReviews.size})", "About").forEachIndexed { idx, label ->
                                    Tab(
                                        selected = selectedSectionTab == idx,
                                        onClick = { selectedSectionTab = idx },
                                        text = { Text(label, fontWeight = FontWeight.Bold) }
                                    )
                                }
                            }

                            if (restaurant.offerTag.isNotBlank() && selectedSectionTab == 0) {
                                TakeIt3DCard(
                                    containerColor = SamosaTurmeric,
                                    depthColor = SamosaSaffron.darken3D(0.3f),
                                    borderColor = SamosaSaffron,
                                    cornerRadius = 16.dp,
                                    depth = 3.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(SamosaCrimson),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("%", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                        }
                                        Column {
                                            Text(
                                                "Flat ${restaurant.offerTag}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = SamosaEspresso
                                            )
                                            Text(
                                                "Use Code: ${restaurant.offerCode.ifBlank { "FOOD50" }} in Cart",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SamosaCocoa
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Tab Body
            when (selectedSectionTab) {
                0 -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recommended Menu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                            FilterChip(
                                selected = vegOnly,
                                onClick = { vegOnly = !vegOnly },
                                label = { Text("Veg Only") }
                            )
                        }
                    }
                    val visibleDishes = if (vegOnly) dishes.filter { it.vegFlag } else dishes
                    if (visibleDishes.isEmpty()) {
                        item {
                            Text(
                                "No dishes available right now.",
                                color = SamosaCocoa,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    } else {
                        items(visibleDishes, key = { it.id }) { dish ->
                            val cartQty = uiState.cart.firstOrNull { it.menuItem.id == dish.id }?.quantity ?: 0
                            DishMenuCard(
                                dish = dish,
                                quantityInCart = cartQty,
                                restaurantOpen = restaurant.openFlag,
                                onAdd = { onAddToCart(dish) },
                                onInc = { onUpdateCartQty(dish.id, 1) },
                                onDec = { onUpdateCartQty(dish.id, -1) }
                            )
                        }
                    }
                }
                1 -> {
                    if (restReviews.isEmpty()) {
                        item {
                            Text(
                                "No reviews yet. Order and leave the first 5-star review!",
                                color = SamosaCocoa,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    } else {
                        items(restReviews, key = { it.id }) { rev ->
                            TakeIt3DCard(
                                containerColor = SamosaCard,
                                depthColor = SamosaCardDepth,
                                borderColor = SamosaBorderWarm,
                                cornerRadius = 18.dp,
                                depth = 4.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(rev.userName, fontWeight = FontWeight.Bold, color = SamosaEspresso)
                                        Text("★ ${rev.rating}.0", color = SamosaChutney, fontWeight = FontWeight.ExtraBold)
                                    }
                                    Text(rev.comment, style = MaterialTheme.typography.bodySmall, color = SamosaCocoa)
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        TakeIt3DCard(
                            containerColor = SamosaCard,
                            depthColor = SamosaCardDepth,
                            borderColor = SamosaBorderWarm,
                            cornerRadius = 20.dp,
                            depth = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("About ${restaurant.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                                Text("Cuisine: ${restaurant.cuisine}", color = SamosaEspresso)
                                Text("Address: ${restaurant.address}", color = SamosaCocoa)
                                Text("Average Prep & Delivery: ${restaurant.deliveryTime}", color = SamosaCocoa)
                                Text("Fulfilled live by Samosa Party Express Cloud.", style = MaterialTheme.typography.labelSmall, color = SamosaCrimson)
                            }
                        }
                    }
                }
            }
        }

        // Sticky Floating 3D Cart Bar
        if (uiState.cartItemCount > 0) {
            TakeIt3DButton(
                onClick = onOpenCart,
                containerColor = SamosaCrimson,
                depthColor = SamosaMaroon,
                contentColor = Color.White,
                cornerRadius = 20.dp,
                depth = 5.dp,
                height = 60.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .fillMaxWidth()
                    .testTag("floating_view_cart_bar")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "${uiState.cartItemCount} item(s) | ₹${uiState.cartItemTotal}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "From ${uiState.cartRestaurantName}",
                            color = SamosaTurmeric,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("View Cart", color = Color.White, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DishMenuCard(
    dish: MenuItem,
    quantityInCart: Int,
    restaurantOpen: Boolean,
    onAdd: () -> Unit,
    onInc: () -> Unit,
    onDec: () -> Unit
) {
    TakeIt3DCard(
        containerColor = SamosaCard,
        depthColor = SamosaCardDepth,
        borderColor = SamosaBorderWarm,
        cornerRadius = 20.dp,
        depth = 4.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .shadow(6.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, SamosaBorderWarm, RoundedCornerShape(16.dp))
            ) {
                FoodPhoto(
                    imageUrl = dish.imageUrl,
                    fallbackKey = dish.name,
                    contentDescription = dish.name,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VegMarkIcon(dish.vegFlag)
                    if (dish.bestsellerFlag) {
                        Surface(shape = RoundedCornerShape(6.dp), color = SamosaTurmeric) {
                            Text("Bestseller", style = MaterialTheme.typography.labelSmall, color = SamosaMaroon, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                        }
                    }
                }
                Text(dish.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                if (dish.description.isNotBlank()) {
                    Text(dish.description, style = MaterialTheme.typography.labelSmall, color = SamosaCocoa, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("₹${dish.price}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                    if (dish.originalPrice > dish.price) {
                        Text(
                            "₹${dish.originalPrice}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SamosaCocoa,
                            textDecoration = TextDecoration.LineThrough
                        )
                    }
                }
            }
            if (!restaurantOpen || !dish.availableFlag) {
                Surface(shape = RoundedCornerShape(10.dp), color = SamosaCream) {
                    Text(
                        if (!dish.availableFlag) "Sold Out" else "Closed",
                        style = MaterialTheme.typography.labelSmall,
                        color = SamosaCocoa,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            } else if (quantityInCart <= 0) {
                TakeIt3DButton(
                    onClick = onAdd,
                    containerColor = SamosaCrimson,
                    depthColor = SamosaMaroon,
                    contentColor = Color.White,
                    cornerRadius = 14.dp,
                    depth = 4.dp,
                    height = 42.dp,
                    modifier = Modifier
                        .width(90.dp)
                        .testTag("add_dish_${dish.id}")
                ) {
                    Text("Add +", fontWeight = FontWeight.ExtraBold)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SamosaCrimson,
                    shadowElevation = 4.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDec, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Remove, "Decrease", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Text("$quantityInCart", color = Color.White, fontWeight = FontWeight.ExtraBold)
                        IconButton(onClick = onInc, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Add, "Increase", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerExploreTab(
    uiState: TakeItUiState,
    onOpenRestaurantDetail: (String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var pureVegOnly by remember { mutableStateOf(false) }
    var highRatingOnly by remember { mutableStateOf(false) }
    var offersOnly by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    val chipCategories = remember(uiState.categories) {
        val dyn = uiState.categories.filter { it.activeFlag }.sortedBy { it.sortOrder }.map { it.name }
        if (dyn.isNotEmpty()) listOf("All") + dyn else TakeItFoodCategories.map { it.name }
    }

    val filtered = remember(uiState.restaurants, selectedCategory, pureVegOnly, highRatingOnly, offersOnly, search) {
        uiState.restaurants.filter { r ->
            val catOk = selectedCategory == "All" || r.category.equals(selectedCategory, ignoreCase = true) || r.cuisine.contains(selectedCategory, ignoreCase = true)
            val vegOk = !pureVegOnly || r.pureVegFlag
            val ratOk = !highRatingOnly || r.rating >= 4.4
            val offOk = !offersOnly || r.offerTag.isNotBlank() || r.offerImageUrl.isNotBlank()
            val qOk = search.isBlank() || r.name.contains(search, ignoreCase = true) || r.cuisine.contains(search, ignoreCase = true)
            catOk && vegOk && ratOk && offOk && qOk
        }
    }

    TakeIt3DBackdrop(SamosaCrimson, SamosaSaffron, baseColor = SamosaCream) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 115.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(y = 4.dp)
                            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                            .background(SamosaSaffron.darken3D(0.3f))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                            .background(Brush.linearGradient(listOf(SamosaMaroon, SamosaCrimson)))
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TakeIt3DIconOrb(
                                icon = Icons.Rounded.Explore,
                                containerColor = SamosaSaffron,
                                depthColor = SamosaSaffron.darken3D(0.35f),
                                iconTint = SamosaEspresso,
                                size = 38.dp
                            )
                            Column {
                                Text("Samosa Party Kitchens", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                Text("Filter by Veg, 4.4+ ratings, offers & categories", style = MaterialTheme.typography.labelSmall, color = SamosaTurmeric)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SamosaCard,
                            border = BorderStroke(1.dp, SamosaSaffron.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Search, "Search Explore", tint = SamosaCrimson, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (search.isEmpty()) {
                                        Text("Search kitchens, samosas, cuisines...", color = SamosaCocoa, fontSize = 13.sp)
                                    }
                                    BasicTextField(
                                        value = search,
                                        onValueChange = { search = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = SamosaEspresso, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                        cursorBrush = SolidColor(SamosaCrimson),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (search.isNotBlank()) {
                                    IconButton(onClick = { search = "" }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Rounded.Close, "Clear", tint = SamosaCocoa, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = highRatingOnly,
                            onClick = { highRatingOnly = !highRatingOnly },
                            label = { Text("Ratings 4.4+") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = offersOnly,
                            onClick = { offersOnly = !offersOnly },
                            label = { Text("Offers") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = pureVegOnly,
                            onClick = { pureVegOnly = !pureVegOnly },
                            label = { Text("Pure Veg") }
                        )
                    }
                    items(chipCategories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No kitchens match these filters.", color = SamosaCocoa)
                    }
                }
            } else {
                items(filtered, key = { "exp_${it.id}" }) { r ->
                    FullRestaurantCard(
                        restaurant = r,
                        isFavorite = uiState.profile.favoriteRestaurantIds.contains(r.id),
                        onToggleFavorite = { onToggleFavorite(r.id) },
                        onClick = { onOpenRestaurantDetail(r.id) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}
