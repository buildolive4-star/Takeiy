package com.example.takeit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.takeit.alerts.TakeItAlertType
import com.example.takeit.alerts.TakeItAppNotification
import com.example.takeit.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TakeItNotificationCenterSheet(
    notifications: List<TakeItAppNotification>,
    darkAdminTheme: Boolean,
    onDismiss: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onTestAlert: () -> Unit
) {
    val sheetBg = if (darkAdminTheme) AdminSurface else SamosaCream
    val cardBg = if (darkAdminTheme) AdminCard else SamosaCard
    val borderCol = if (darkAdminTheme) AdminBorder else SamosaBorderWarm
    val titleCol = if (darkAdminTheme) AdminInk else SamosaEspresso
    val mutedCol = if (darkAdminTheme) AdminMuted else SamosaCocoa
    val accentCol = if (darkAdminTheme) AdminGold else SamosaCrimson

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TakeIt3DIconOrb(
                        icon = Icons.Rounded.NotificationsActive,
                        containerColor = accentCol,
                        iconTint = if (darkAdminTheme) AdminBg else Color.White,
                        size = 40.dp
                    )
                    Column {
                        Text(
                            text = "Live Alerts & Notifications",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = titleCol
                        )
                        Text(
                            text = "Strong vibration + sound enabled",
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedCol
                        )
                    }
                }
                if (notifications.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier.testTag("notifications_clear_all_btn")
                    ) {
                        Text("Clear", color = accentCol, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onTestAlert,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accentCol.copy(alpha = 0.16f),
                        contentColor = accentCol
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("notifications_test_vibrate_sound_btn")
                ) {
                    Icon(Icons.Rounded.Vibration, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Sound & Vibrate", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (notifications.any { it.unread }) {
                    OutlinedButton(
                        onClick = onMarkAllRead,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("notifications_mark_read_btn")
                    ) {
                        Text("Mark Read", color = titleCol, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (notifications.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = mutedCol,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            "No alerts yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = titleCol
                        )
                        Text(
                            "You will get instant alerts with strong vibration & sound whenever new items are uploaded or orders arrive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedCol
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(notifications, key = { it.id }) { item ->
                        val typeColor = when (item.type) {
                            TakeItAlertType.NEW_ORDER -> if (darkAdminTheme) AdminEmerald else SamosaChutney
                            TakeItAlertType.UPLOAD_LIVE -> if (darkAdminTheme) AdminGold else SamosaCrimson
                            TakeItAlertType.ORDER_UPDATE -> if (darkAdminTheme) AdminCyan else SamosaSaffron
                            TakeItAlertType.OFFER_ALERT -> Color(0xFF9333EA)
                        }
                        val typeIcon = when (item.type) {
                            TakeItAlertType.NEW_ORDER -> Icons.Rounded.ReceiptLong
                            TakeItAlertType.UPLOAD_LIVE -> Icons.Rounded.CloudUpload
                            TakeItAlertType.ORDER_UPDATE -> Icons.Rounded.DeliveryDining
                            TakeItAlertType.OFFER_ALERT -> Icons.Rounded.LocalOffer
                        }
                        val timeText = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(item.timestampMs))

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardBg,
                            border = BorderStroke(
                                if (item.unread) 1.5.dp else 1.dp,
                                if (item.unread) typeColor.copy(alpha = 0.65f) else borderCol
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(typeColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(typeIcon, contentDescription = item.type.label, tint = typeColor, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = titleCol,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = timeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = mutedCol
                                        )
                                    }
                                    Text(
                                        text = item.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mutedCol
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
