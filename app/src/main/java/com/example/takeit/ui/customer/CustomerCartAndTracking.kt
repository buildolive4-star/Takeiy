package com.example.takeit.ui.customer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.network.TakeItPaymentBus
import com.example.network.TakeItPaymentGateway
import com.example.takeit.model.*
import com.example.takeit.theme.*
import com.example.takeit.ui.components.LeafletTrackingMap
import com.example.takeit.ui.components.TAKEIT_UPI_ID
import com.example.takeit.ui.components.TakeIt3DBackdrop
import com.example.takeit.ui.components.TakeIt3DButton
import com.example.takeit.ui.components.TakeIt3DCard
import com.example.takeit.ui.components.TakeIt3DIconOrb
import com.example.takeit.ui.components.UpiQrConfirmDialog
import com.example.takeit.ui.components.UpiQrInlineCard
import com.example.takeit.ui.components.autofetchCurrentAddress
import com.example.takeit.ui.components.darken3D
import com.example.takeit.ui.components.lighten3D
import com.example.takeit.viewmodel.TakeItUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerCartScreen(
    uiState: TakeItUiState,
    onBack: () -> Unit,
    onUpdateQty: (String, Int) -> Unit,
    onClearCart: () -> Unit,
    onApplyCoupon: (PromoCoupon) -> Unit,
    onRemoveCoupon: () -> Unit,
    onOpenAddresses: () -> Unit,
    onPlaceOrder: (method: String, payStatus: String, payRef: String, deliveryAddress: String, customerPhone: String, onCreated: (String) -> Unit) -> Unit,
    onOrderCreated: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var selectedMethod by remember { mutableStateOf("RAZORPAY") } // RAZORPAY, UPI, WALLET, COD
    var showCouponSheet by remember { mutableStateOf(false) }
    var showUpiQrDialog by remember { mutableStateOf(false) }
    var pendingOrderRef by remember { mutableStateOf<String?>(null) }
    var isVerifyingPayment by remember { mutableStateOf(false) }

    var checkoutPhone by remember { mutableStateOf(uiState.profile.phone) }
    var checkoutAddress by remember {
        mutableStateOf(
            listOf(uiState.profile.activeAddressLabel, uiState.profile.activeAddressLine)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
        )
    }
    var showValidationError by remember { mutableStateOf(false) }
    var isAutoFetchingGps by remember { mutableStateOf(false) }

    fun runCheckoutAutoFetch() {
        isAutoFetchingGps = true
        autofetchCurrentAddress(
            context = context,
            scope = scope,
            onSuccess = { _, _, _, _, fullAddr, _ ->
                isAutoFetchingGps = false
                if (fullAddr.isNotBlank()) {
                    checkoutAddress = fullAddr
                    onShowMessage("GPS address auto-fetched!")
                }
            },
            onError = { err ->
                isAutoFetchingGps = false
                onShowMessage(err)
            }
        )
    }

    val checkoutLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            runCheckoutAutoFetch()
        } else {
            onShowMessage("Location permission denied. Enter address manually or pick from Saved Addresses.")
        }
    }

    LaunchedEffect(uiState.profile.phone) {
        if (checkoutPhone.isBlank() && uiState.profile.phone.isNotBlank()) {
            checkoutPhone = uiState.profile.phone
        }
    }
    LaunchedEffect(uiState.profile.activeAddressLabel, uiState.profile.activeAddressLine) {
        val profileAddr = listOf(uiState.profile.activeAddressLabel, uiState.profile.activeAddressLine)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
        if (profileAddr.isNotBlank()) {
            checkoutAddress = profileAddr
        }
    }

    val cleanPhoneDigits = checkoutPhone.filter { it.isDigit() }
    val isPhoneValid = cleanPhoneDigits.length in 10..13
    val isAddressValid = checkoutAddress.trim().length >= 6

    LaunchedEffect(Unit) {
        TakeItPaymentBus.results.collect { res ->
            if (res.orderRef == pendingOrderRef && res.status.equals("success", ignoreCase = true)) {
                pendingOrderRef = null
                isVerifyingPayment = false
                onPlaceOrder("RAZORPAY", "PAID", res.paymentId, checkoutAddress.trim(), checkoutPhone.trim(), onOrderCreated)
            }
        }
    }

    DisposableEffect(lifecycleOwner, pendingOrderRef) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && pendingOrderRef != null && !isVerifyingPayment) {
                val ref = pendingOrderRef ?: return@LifecycleEventObserver
                scope.launch {
                    isVerifyingPayment = true
                    val verified = TakeItPaymentGateway.checkPaymentStatus(ref)
                    isVerifyingPayment = false
                    if (verified != null) {
                        pendingOrderRef = null
                        onPlaceOrder("RAZORPAY", "PAID", verified.paymentId, checkoutAddress.trim(), checkoutPhone.trim(), onOrderCreated)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val triggerPayment: () -> Unit = {
        if (!isPhoneValid || !isAddressValid) {
            showValidationError = true
            val missingMsg = when {
                !isPhoneValid && !isAddressValid -> "Please enter your Delivery Address and 10-digit Mobile Number first!"
                !isPhoneValid -> "Please enter a valid 10-digit Mobile Number so Admin & Rider can reach you!"
                else -> "Please enter your complete Delivery Address before placing your order!"
            }
            onShowMessage(missingMsg)
        } else {
            showValidationError = false
            when (selectedMethod) {
                "RAZORPAY" -> {
                    val ref = "TKF_${System.currentTimeMillis()}"
                    pendingOrderRef = ref
                    val launched = TakeItPaymentGateway.launchChromePayment(
                        context = context,
                        orderRef = ref,
                        amount = uiState.cartTotalPayable,
                        serviceType = "FOOD",
                        itemTitle = uiState.cartRestaurantName,
                        customerName = uiState.profile.name.ifBlank { uiState.displayName },
                        customerPhone = checkoutPhone.trim(),
                        userId = uiState.uid
                    )
                    if (!launched) {
                        pendingOrderRef = null
                        onShowMessage("Could not open browser for Razorpay Checkout.")
                    }
                }
                "UPI" -> {
                    showUpiQrDialog = true
                }
                "WALLET" -> onPlaceOrder(
                    "WALLET",
                    "PAID",
                    "WALLET_${System.currentTimeMillis()}",
                    checkoutAddress.trim(),
                    checkoutPhone.trim(),
                    onOrderCreated
                )
                else -> onPlaceOrder(
                    "COD",
                    "PENDING",
                    "COD_${System.currentTimeMillis()}",
                    checkoutAddress.trim(),
                    checkoutPhone.trim(),
                    onOrderCreated
                )
            }
        }
    }

    Scaffold(
        containerColor = SamosaCream,
        topBar = {
            TopAppBar(
                title = { Text("Your Cart", fontWeight = FontWeight.ExtraBold, color = SamosaEspresso) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = SamosaEspresso)
                    }
                },
                actions = {
                    if (uiState.cart.isNotEmpty()) {
                        IconButton(onClick = onClearCart) {
                            Icon(Icons.Rounded.DeleteOutline, "Clear Cart", tint = SamosaCrimson)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SamosaCard)
            )
        },
        bottomBar = {
            if (uiState.cart.isNotEmpty()) {
                Surface(
                    color = SamosaCard,
                    shadowElevation = 18.dp,
                    border = BorderStroke(1.dp, SamosaBorderWarm),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "₹${uiState.cartTotalPayable}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = SamosaEspresso
                            )
                            Text(
                                text = when (selectedMethod) {
                                    "RAZORPAY" -> "via Razorpay UPI/Card"
                                    "UPI" -> "via UPI QR ($TAKEIT_UPI_ID)"
                                    "WALLET" -> "via Samosa Party Wallet"
                                    else -> "Cash on Delivery"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SamosaChutney,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TakeIt3DButton(
                            onClick = triggerPayment,
                            containerColor = SamosaCrimson,
                            depthColor = SamosaMaroon,
                            contentColor = Color.White,
                            cornerRadius = 16.dp,
                            depth = 5.dp,
                            height = 52.dp,
                            modifier = Modifier
                                .widthIn(min = 165.dp)
                                .testTag("sticky_pay_now_button")
                        ) {
                            Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when (selectedMethod) {
                                    "RAZORPAY" -> "Pay ₹${uiState.cartTotalPayable} →"
                                    "UPI" -> "Scan QR ₹${uiState.cartTotalPayable} →"
                                    "WALLET" -> "Pay Wallet ₹${uiState.cartTotalPayable} →"
                                    else -> "Place Order ₹${uiState.cartTotalPayable} →"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        TakeIt3DBackdrop(SamosaCrimson, SamosaSaffron, baseColor = SamosaCream) {
            if (uiState.cart.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    TakeIt3DCard(
                        containerColor = SamosaCard,
                        depthColor = SamosaCardDepth,
                        borderColor = SamosaBorderWarm,
                        cornerRadius = 26.dp,
                        depth = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp)
                        ) {
                            TakeIt3DIconOrb(
                                icon = Icons.Rounded.ShoppingBag,
                                containerColor = SamosaCrimson,
                                iconTint = Color.White,
                                size = 72.dp
                            )
                            Text("Your Samosa Party cart is empty", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso, textAlign = TextAlign.Center)
                            Text("Add crispy samosas, chai & delicious meals to start ordering!", color = SamosaCocoa, textAlign = TextAlign.Center)
                            TakeIt3DButton(
                                onClick = onBack,
                                containerColor = SamosaCrimson,
                                depthColor = SamosaMaroon,
                                height = 50.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Explore Kitchens", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 3D Kitchen Header Card
                    item {
                        TakeIt3DCard(
                            containerColor = SamosaCard,
                            depthColor = SamosaCardDepth,
                            borderColor = SamosaBorderWarm,
                            cornerRadius = 20.dp,
                            depth = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.img_samosa_party_icon),
                                    contentDescription = "Samosa Party Kitchen",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .shadow(4.dp, CircleShape)
                                        .clip(CircleShape)
                                        .border(1.5.dp, SamosaSaffron, CircleShape)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(uiState.cartRestaurantName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                                    Text(
                                        "Delivering to ${uiState.profile.activeAddressLabel}: ${uiState.profile.activeAddressLine}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SamosaCocoa,
                                        maxLines = 1
                                    )
                                }
                                TextButton(onClick = onOpenAddresses) {
                                    Text("GPS / Saved", color = SamosaCrimson, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Mandatory Delivery Address & Mobile Number Card (Shown to Admin & Rider)
                    item {
                        TakeIt3DCard(
                            containerColor = SamosaCard,
                            depthColor = SamosaCardDepth,
                            borderColor = if (showValidationError && (!isPhoneValid || !isAddressValid)) SamosaCrimson else SamosaSaffron.copy(alpha = 0.7f),
                            cornerRadius = 20.dp,
                            depth = 5.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TakeIt3DIconOrb(
                                            icon = Icons.Rounded.ContactPhone,
                                            containerColor = SamosaCrimson,
                                            iconTint = Color.White,
                                            size = 34.dp
                                        )
                                        Column {
                                            Text(
                                                "Delivery Details (Required)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = SamosaEspresso
                                            )
                                            Text(
                                                "Shared with Admin & Rider for fast delivery",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SamosaCocoa
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isPhoneValid && isAddressValid) SamosaChutney.copy(alpha = 0.14f) else SamosaCrimson.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = if (isPhoneValid && isAddressValid) "READY ✓" else "REQUIRED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isPhoneValid && isAddressValid) SamosaChutney else SamosaCrimson,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = checkoutPhone,
                                    onValueChange = { input ->
                                        if (input.length <= 15) checkoutPhone = input
                                    },
                                    label = { Text("Mobile Number *") },
                                    placeholder = { Text("e.g. 9876543210") },
                                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null, tint = SamosaCrimson) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    isError = showValidationError && !isPhoneValid,
                                    supportingText = {
                                        if (showValidationError && !isPhoneValid) {
                                            Text("Enter a valid 10-digit mobile number", color = SamosaCrimson)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("checkout_mobile_input")
                                )

                                OutlinedTextField(
                                    value = checkoutAddress,
                                    onValueChange = { checkoutAddress = it },
                                    label = { Text("Complete Delivery Address *") },
                                    placeholder = { Text("House / Flat No., Street, Landmark, Area") },
                                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = SamosaCrimson) },
                                    minLines = 2,
                                    maxLines = 3,
                                    isError = showValidationError && !isAddressValid,
                                    supportingText = {
                                        if (showValidationError && !isAddressValid) {
                                            Text("Enter full address (House/Flat, Street & Landmark)", color = SamosaCrimson)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("checkout_address_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TakeIt3DButton(
                                        onClick = {
                                            val fineOk = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.ACCESS_FINE_LOCATION
                                            ) == PackageManager.PERMISSION_GRANTED
                                            val coarseOk = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (fineOk || coarseOk) {
                                                runCheckoutAutoFetch()
                                            } else {
                                                checkoutLocationLauncher.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                                    )
                                                )
                                            }
                                        },
                                        enabled = !isAutoFetchingGps,
                                        containerColor = SamosaChutney,
                                        depthColor = SamosaChutney.darken3D(0.35f),
                                        contentColor = Color.White,
                                        cornerRadius = 14.dp,
                                        depth = 3.dp,
                                        height = 44.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("checkout_autofetch_gps_btn")
                                    ) {
                                        if (isAutoFetchingGps) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Fetching GPS...", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                        } else {
                                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Auto-Fetch GPS", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = onOpenAddresses,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, SamosaBorderWarm),
                                        modifier = Modifier
                                            .height(44.dp)
                                            .testTag("checkout_open_saved_addresses_btn")
                                    ) {
                                        Icon(Icons.Rounded.Map, contentDescription = null, tint = SamosaCrimson, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Map / Saved", color = SamosaEspresso, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }

                                if (uiState.addresses.isNotEmpty()) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(uiState.addresses) { saved ->
                                            val formatted = listOf(saved.label, saved.fullAddress, saved.areaStreet, saved.landmark)
                                                .filter { it.isNotBlank() }
                                                .distinct()
                                                .joinToString(", ")
                                            AssistChip(
                                                onClick = {
                                                    checkoutAddress = formatted
                                                    if (checkoutPhone.isBlank() && saved.receiverPhone.isNotBlank()) {
                                                        checkoutPhone = saved.receiverPhone
                                                    }
                                                },
                                                label = { Text(saved.label, fontWeight = FontWeight.Bold) },
                                                leadingIcon = { Icon(Icons.Rounded.Place, null, modifier = Modifier.size(15.dp)) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3D Cart Items List
                    item {
                        TakeIt3DCard(
                            containerColor = SamosaCard,
                            depthColor = SamosaCardDepth,
                            borderColor = SamosaBorderWarm,
                            cornerRadius = 20.dp,
                            depth = 5.dp
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                uiState.cart.forEachIndexed { index, item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FoodPhoto(
                                            imageUrl = item.menuItem.imageUrl,
                                            fallbackKey = item.menuItem.name,
                                            contentDescription = item.menuItem.name,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .shadow(4.dp, RoundedCornerShape(12.dp))
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                VegMarkIcon(item.menuItem.vegFlag)
                                                Text(item.menuItem.name, fontWeight = FontWeight.Bold, color = SamosaEspresso)
                                            }
                                            Text("₹${item.menuItem.price} each", style = MaterialTheme.typography.labelSmall, color = SamosaCocoa)
                                        }
                                        Surface(shape = RoundedCornerShape(12.dp), color = SamosaCream, border = BorderStroke(1.dp, SamosaBorderWarm)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(onClick = { onUpdateQty(item.menuItem.id, -1) }, modifier = Modifier.size(30.dp)) {
                                                    Icon(Icons.Rounded.Remove, "Dec", tint = SamosaCrimson, modifier = Modifier.size(16.dp))
                                                }
                                                Text("${item.quantity}", fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                                                IconButton(onClick = { onUpdateQty(item.menuItem.id, 1) }, modifier = Modifier.size(30.dp)) {
                                                    Icon(Icons.Rounded.Add, "Inc", tint = SamosaCrimson, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                        Text(
                                            "₹${item.menuItem.price * item.quantity}",
                                            fontWeight = FontWeight.ExtraBold,
                                            color = SamosaEspresso
                                        )
                                    }
                                    if (index < uiState.cart.lastIndex) HorizontalDivider(color = SamosaBorderWarm)
                                }
                            }
                        }
                    }

                    // 3D Apply Coupon Card
                    item {
                        TakeIt3DCard(
                            containerColor = SamosaCard,
                            depthColor = SamosaCardDepth,
                            borderColor = SamosaBorderWarm,
                            cornerRadius = 20.dp,
                            depth = 4.dp,
                            onClick = { showCouponSheet = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("apply_coupon_row")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TakeIt3DIconOrb(
                                        icon = Icons.Rounded.LocalOffer,
                                        containerColor = SamosaChutney,
                                        size = 38.dp
                                    )
                                    Column {
                                        Text(
                                            if (uiState.appliedCoupon != null) "Coupon Applied: ${uiState.appliedCoupon.code}" else "Apply Party Coupon",
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (uiState.appliedCoupon != null) SamosaChutney else SamosaEspresso
                                        )
                                        Text(
                                            if (uiState.appliedCoupon != null) "You saved ₹${uiState.calculatedDiscount}!" else "${uiState.coupons.count { it.activeFlag }} live offers available",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SamosaCocoa
                                        )
                                    }
                                }
                                if (uiState.appliedCoupon != null) {
                                    TextButton(onClick = onRemoveCoupon) {
                                        Text("Remove", color = SamosaCrimson, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = SamosaCocoa)
                                }
                            }
                        }
                    }

                    // 3D Payment Method Selection Card
                    item {
                        TakeIt3DCard(
                            containerColor = SamosaCard,
                            depthColor = SamosaCardDepth,
                            borderColor = SamosaBorderWarm,
                            cornerRadius = 20.dp,
                            depth = 5.dp
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Choose Payment Method", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                                val methods = listOf(
                                    Triple("UPI", "Scan & Pay via UPI QR (GPay / PhonePe)", "UPI ID: $TAKEIT_UPI_ID • Brijmohan Chaudhari"),
                                    Triple("RAZORPAY", "UPI / Cards / NetBanking (Razorpay Chrome)", "Instant verified online payment via jaiambey.shop"),
                                    Triple("WALLET", "Samosa Party Wallet (Balance: ₹${uiState.profile.walletBalance.toInt()})", "Pay instantly with zero checkout wait"),
                                    Triple("COD", "Cash on Delivery", "Pay cash or UPI to delivery partner at doorstep")
                                )
                                methods.forEach { (code, title, sub) ->
                                    val selected = selectedMethod == code
                                    TakeIt3DCard(
                                        containerColor = if (selected) SamosaTurmeric else SamosaCream,
                                        depthColor = if (selected) SamosaSaffron.darken3D(0.28f) else SamosaCardDepth,
                                        borderColor = if (selected) SamosaCrimson else SamosaBorderWarm,
                                        cornerRadius = 15.dp,
                                        depth = if (selected) 4.dp else 2.dp,
                                        onClick = { selectedMethod = code },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("payment_method_${code.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(selected = selected, onClick = { selectedMethod = code })
                                            Spacer(Modifier.width(6.dp))
                                            Column {
                                                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = SamosaEspresso)
                                                Text(sub, style = MaterialTheme.typography.labelSmall, color = SamosaCocoa)
                                            }
                                        }
                                    }
                                }
                                if (selectedMethod == "UPI") {
                                    UpiQrInlineCard(
                                        amount = uiState.cartTotalPayable,
                                        orderNote = "Samosa Party - ${uiState.cartRestaurantName}",
                                        onShowMessage = onShowMessage
                                    )
                                }
                            }
                        }
                    }

                    // 3D Bill Breakdown with Saffron 3D Total Payable Slab
                    item {
                        TakeIt3DCard(
                            containerColor = SamosaCard,
                            depthColor = SamosaCardDepth,
                            borderColor = SamosaBorderWarm,
                            cornerRadius = 20.dp,
                            depth = 5.dp
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                BillRow("Item Total", "₹${uiState.cartItemTotal}")
                                BillRow(
                                    "Delivery Fee",
                                    if (uiState.calculatedDeliveryFee == 0) "FREE" else "₹${uiState.calculatedDeliveryFee}",
                                    valueColor = if (uiState.calculatedDeliveryFee == 0) SamosaChutney else SamosaEspresso
                                )
                                if (uiState.calculatedPlatformFee > 0) {
                                    BillRow("Platform Fee", "₹${uiState.calculatedPlatformFee}")
                                }
                                if (uiState.calculatedGst > 0) {
                                    BillRow("GST (${uiState.config.gstPercent}%)", "₹${uiState.calculatedGst}")
                                }
                                if (uiState.calculatedExtraCharge > 0) {
                                    BillRow(
                                        uiState.config.extraChargeLabel.ifBlank { "Extra Charge" },
                                        "₹${uiState.calculatedExtraCharge}"
                                    )
                                }
                                if (uiState.calculatedDiscount > 0) {
                                    BillRow("Coupon Discount", "- ₹${uiState.calculatedDiscount}", valueColor = SamosaChutney)
                                }
                                Spacer(Modifier.height(4.dp))
                                TakeIt3DCard(
                                    containerColor = SamosaSaffron,
                                    depthColor = SamosaSaffron.darken3D(0.35f),
                                    borderColor = SamosaTurmeric,
                                    cornerRadius = 16.dp,
                                    depth = 4.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Total Payable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                                        Text("₹${uiState.cartTotalPayable}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                                    }
                                }
                            }
                        }
                    }

                    // Pending Chrome Payment Check Banner
                    if (pendingOrderRef != null) {
                        item {
                            TakeIt3DCard(
                                containerColor = SamosaTurmeric,
                                depthColor = SamosaSaffron.darken3D(0.3f),
                                borderColor = SamosaSaffron,
                                cornerRadius = 18.dp,
                                depth = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Completed Razorpay in Chrome?", fontWeight = FontWeight.Bold, color = SamosaEspresso)
                                    Button(
                                        onClick = {
                                            val ref = pendingOrderRef ?: return@Button
                                            scope.launch {
                                                isVerifyingPayment = true
                                                val verified = TakeItPaymentGateway.checkPaymentStatus(ref)
                                                isVerifyingPayment = false
                                                if (verified != null) {
                                                    pendingOrderRef = null
                                                    onPlaceOrder("RAZORPAY", "PAID", verified.paymentId, checkoutAddress.trim(), checkoutPhone.trim(), onOrderCreated)
                                                } else {
                                                    onShowMessage("Payment not verified yet on server. Complete payment in Chrome.")
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SamosaChutney)
                                    ) {
                                        Text(if (isVerifyingPayment) "Checking..." else "Verify Now")
                                    }
                                }
                            }
                        }
                    }

                    // 3D Proceed to Pay Button
                    item {
                        TakeIt3DButton(
                            onClick = triggerPayment,
                            containerColor = SamosaCrimson,
                            depthColor = SamosaMaroon,
                            contentColor = Color.White,
                            cornerRadius = 24.dp,
                            depth = 5.dp,
                            height = 54.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("proceed_to_pay_button")
                        ) {
                            Text(
                                when (selectedMethod) {
                                    "RAZORPAY" -> "Proceed to Pay ₹${uiState.cartTotalPayable} →"
                                    "UPI" -> "Scan QR & Confirm ₹${uiState.cartTotalPayable} →"
                                    "WALLET" -> "Pay ₹${uiState.cartTotalPayable} via Wallet →"
                                    else -> "Place COD Order ₹${uiState.cartTotalPayable} →"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(Modifier.navigationBarsPadding())
                    }
                }
            }
        }
    }

    if (showUpiQrDialog) {
        UpiQrConfirmDialog(
            amount = uiState.cartTotalPayable,
            orderNote = "Samosa Party - ${uiState.cartRestaurantName}",
            onDismiss = { showUpiQrDialog = false },
            onConfirmPaid = { utrRef ->
                showUpiQrDialog = false
                onPlaceOrder(
                    "UPI",
                    "PENDING",
                    utrRef,
                    checkoutAddress.trim(),
                    checkoutPhone.trim(),
                    onOrderCreated
                )
            },
            onShowMessage = onShowMessage
        )
    }

    if (showCouponSheet) {
        AlertDialog(
            onDismissRequest = { showCouponSheet = false },
            title = { Text("Live Samosa Party Coupons", fontWeight = FontWeight.ExtraBold) },
            text = {
                val activeCoupons = uiState.coupons.filter { it.activeFlag }
                if (activeCoupons.isEmpty()) {
                    Text("No active coupons right now.", color = SamosaCocoa)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        activeCoupons.forEach { c ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SamosaCream,
                                border = BorderStroke(1.dp, SamosaBorderWarm),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onApplyCoupon(c)
                                        showCouponSheet = false
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(c.code, fontWeight = FontWeight.ExtraBold, color = SamosaCrimson)
                                        Text("APPLY", fontWeight = FontWeight.ExtraBold, color = SamosaChutney)
                                    }
                                    Text(c.title, fontWeight = FontWeight.Bold, color = SamosaEspresso)
                                    Text("${c.description} (Min ₹${c.minOrderAmount})", style = MaterialTheme.typography.labelSmall, color = SamosaCocoa)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCouponSheet = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun BillRow(label: String, value: String, valueColor: Color = SamosaEspresso) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SamosaCocoa)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOrderScreen(
    orderId: String,
    uiState: TakeItUiState,
    onBack: () -> Unit,
    onCancelOrder: (String) -> Unit,
    onOrderDelivered: (String) -> Unit
) {
    val context = LocalContext.current
    val order = uiState.myOrders.firstOrNull { it.id == orderId }

    LaunchedEffect(order?.status) {
        if (order?.status == "DELIVERED") {
            onOrderDelivered(order.id)
        }
    }

    if (order == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Loading live order...", fontWeight = FontWeight.Bold)
                TextButton(onClick = onBack) { Text("Back") }
            }
        }
        return
    }

    val progressTarget = when (order.status) {
        "PLACED" -> 0.15f
        "CONFIRMED" -> 0.35f
        "PREPARING" -> 0.55f
        "OUT_FOR_DELIVERY" -> 0.82f
        "DELIVERED" -> 1.0f
        else -> 0.05f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(700),
        label = "deliveryRouteProgress"
    )
    val inf = rememberInfiniteTransition(label = "trackBeacon")
    val beaconPulse by inf.animateFloat(
        initialValue = 26f,
        targetValue = 40f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "beaconPulse"
    )

    Scaffold(
        containerColor = SamosaCream,
        topBar = {
            TopAppBar(
                title = { Text("Track Order • ${order.orderNumber}", fontWeight = FontWeight.ExtraBold, color = SamosaEspresso) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = SamosaEspresso)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SamosaCard)
            )
        }
    ) { padding ->
        TakeIt3DBackdrop(SamosaChutney, SamosaSaffron, baseColor = SamosaCream) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 3D Live OpenStreetMap + Leaflet Route Map
                item {
                    TakeIt3DCard(
                        containerColor = Color(0xFFE8F1FF),
                        depthColor = SamosaCardDepth,
                        borderColor = SamosaBorderWarm,
                        cornerRadius = 24.dp,
                        depth = 6.dp,
                        shadowElevation = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                        ) {
                            LeafletTrackingMap(
                                pickupLat = order.pickupLat,
                                pickupLng = order.pickupLng,
                                pickupTitle = order.restaurantName,
                                dropLat = order.deliveryLat,
                                dropLng = order.deliveryLng,
                                dropTitle = order.deliveryAddress,
                                riderLabel = order.riderName.ifBlank { "Samosa Party Rider" },
                                progressFraction = animatedProgress,
                                accentHex = "#C81E2B",
                                modifier = Modifier.fillMaxSize()
                            )

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SamosaCard,
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    "🔴 ${order.restaurantName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SamosaEspresso,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SamosaChutney,
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    "OTP: ${order.otp}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // 3D ETA & 4-Step Status Card
                item {
                    TakeIt3DCard(
                        containerColor = SamosaCard,
                        depthColor = SamosaCardDepth,
                        borderColor = SamosaBorderWarm,
                        cornerRadius = 24.dp,
                        depth = 5.dp
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        when (order.status) {
                                            "PLACED" -> "Order received by Samosa Party"
                                            "CONFIRMED" -> "Kitchen confirmed your order"
                                            "PREPARING" -> "Chef is frying & packing fresh samosas"
                                            "OUT_FOR_DELIVERY" -> "Your order is on the way!"
                                            "CANCELLED" -> "Order Cancelled"
                                            "REFUNDED" -> "Order Refunded to Wallet"
                                            else -> "Order Delivered!"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = SamosaEspresso
                                    )
                                    if (order.status !in listOf("CANCELLED", "REFUNDED", "DELIVERED")) {
                                        Text(
                                            "Arriving in ${order.etaMinutes} min",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = SamosaChutney,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                TakeIt3DIconOrb(
                                    icon = Icons.Rounded.DeliveryDining,
                                    containerColor = SamosaCrimson,
                                    size = 50.dp
                                )
                            }

                            Surface(shape = RoundedCornerShape(16.dp), color = SamosaCream, border = BorderStroke(1.dp, SamosaBorderWarm)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            "Rider: ${order.riderName.ifBlank { "Assigning Rider..." }}",
                                            fontWeight = FontWeight.ExtraBold,
                                            color = SamosaEspresso
                                        )
                                        Text(
                                            listOf(order.riderVehicle, order.riderPhone).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Live assignment from Samosa Party Ops" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SamosaCocoa
                                        )
                                    }
                                    if (order.riderPhone.isNotBlank()) {
                                        TakeIt3DIconOrb(
                                            icon = Icons.Rounded.Call,
                                            containerColor = SamosaChutney,
                                            size = 42.dp,
                                            contentDescription = "Call Rider",
                                            onClick = {
                                                val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.riderPhone}"))
                                                runCatching { context.startActivity(dial) }
                                            }
                                        )
                                    }
                                }
                            }

                            val steps = listOf(
                                "Order\nPlaced" to (order.status in listOf("PLACED", "CONFIRMED", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED")),
                                "Preparing" to (order.status in listOf("PREPARING", "OUT_FOR_DELIVERY", "DELIVERED")),
                                "Out for\nDelivery" to (order.status in listOf("OUT_FOR_DELIVERY", "DELIVERED")),
                                "Delivered" to (order.status == "DELIVERED")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                steps.forEach { (label, done) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
                                        TakeIt3DIconOrb(
                                            icon = Icons.Rounded.Check,
                                            containerColor = if (done) SamosaChutney else SamosaBorderWarm,
                                            depthColor = if (done) SamosaChutney.darken3D(0.35f) else SamosaCardDepth,
                                            iconTint = if (done) Color.White else SamosaCocoa,
                                            size = 34.dp
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (done) SamosaEspresso else SamosaCocoa,
                                            fontWeight = if (done) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3D Order Details Card
                item {
                    TakeIt3DCard(
                        containerColor = SamosaCard,
                        depthColor = SamosaCardDepth,
                        borderColor = SamosaBorderWarm,
                        cornerRadius = 20.dp,
                        depth = 4.dp
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Order Details", fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                            Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium, color = SamosaEspresso)
                            Text("Address: ${order.deliveryAddress}", style = MaterialTheme.typography.labelSmall, color = SamosaCocoa)
                            Text("Total: ₹${order.totalAmount} • ${order.paymentMethod} (${order.paymentStatus})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = SamosaCrimson)
                            if (order.status == "PLACED") {
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { onCancelOrder(order.id) },
                                    border = BorderStroke(1.dp, SamosaCrimson),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Cancel Order", color = SamosaCrimson, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderDeliveredCelebrationScreen(
    orderId: String,
    uiState: TakeItUiState,
    onSubmitReview: (orderId: String, restaurantId: String, rating: Int, comment: String) -> Unit,
    onGoHome: () -> Unit
) {
    val order = uiState.myOrders.firstOrNull { it.id == orderId }
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf((order?.rating ?: 0) > 0) }

    val inf = rememberInfiniteTransition(label = "celeb3D")
    val orbFloat by inf.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "celebOrb"
    )

    TakeIt3DBackdrop(
        accentPrimary = SamosaChutney,
        accentSecondary = SamosaSaffron,
        baseColor = SamosaCream
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(12.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.graphicsLayer { translationY = orbFloat }) {
                    TakeIt3DIconOrb(
                        icon = Icons.Rounded.Check,
                        containerColor = SamosaChutney,
                        depthColor = SamosaChutney.darken3D(0.4f),
                        size = 92.dp
                    )
                }
                Text("Order Delivered!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                Text("Enjoy your Samosa Party feast from ${order?.restaurantName ?: "Samosa Party"} 🎉", color = SamosaCocoa, textAlign = TextAlign.Center)

                Box(
                    modifier = Modifier
                        .size(146.dp)
                        .shadow(14.dp, CircleShape)
                        .clip(CircleShape)
                        .border(4.dp, SamosaSaffron, CircleShape)
                ) {
                    Image(
                        painter = painterResource(resolveFoodDrawable(order?.restaurantName ?: "samosa")),
                        contentDescription = "Delivered Meal",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (!submitted && order != null) {
                    TakeIt3DCard(
                        containerColor = SamosaCard,
                        depthColor = SamosaCardDepth,
                        borderColor = SamosaBorderWarm,
                        cornerRadius = 22.dp,
                        depth = 5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Rate Your Meal", fontWeight = FontWeight.ExtraBold, color = SamosaEspresso)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (1..5).forEach { star ->
                                    IconButton(onClick = { rating = star }) {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = "$star star",
                                            tint = if (star <= rating) SamosaSaffron else SamosaBorderWarm,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = comment,
                                onValueChange = { comment = it },
                                placeholder = { Text("Write a quick review...") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            )
                            TakeIt3DButton(
                                onClick = {
                                    onSubmitReview(order.id, order.restaurantId, rating, comment)
                                    submitted = true
                                },
                                containerColor = SamosaSaffron,
                                depthColor = SamosaSaffron.darken3D(0.35f),
                                contentColor = SamosaEspresso,
                                cornerRadius = 24.dp,
                                depth = 4.dp,
                                height = 48.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Submit Rating ★", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                } else {
                    Surface(shape = RoundedCornerShape(50), color = SamosaChutneySoft) {
                        Text(
                            "Thank you for rating ${order?.rating ?: rating}★!",
                            color = SamosaChutney,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            TakeIt3DButton(
                onClick = onGoHome,
                containerColor = SamosaCrimson,
                depthColor = SamosaMaroon,
                contentColor = Color.White,
                cornerRadius = 24.dp,
                depth = 5.dp,
                height = 54.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Back to Home", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
