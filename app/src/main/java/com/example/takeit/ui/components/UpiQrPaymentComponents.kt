package com.example.takeit.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.takeit.theme.SamosaBorderWarm
import com.example.takeit.theme.SamosaCard
import com.example.takeit.theme.SamosaCardDepth
import com.example.takeit.theme.SamosaChutney
import com.example.takeit.theme.SamosaCocoa
import com.example.takeit.theme.SamosaCream
import com.example.takeit.theme.SamosaCrimson
import com.example.takeit.theme.SamosaEspresso
import com.example.takeit.theme.SamosaMaroon
import com.example.takeit.theme.SamosaSaffron
import com.example.takeit.theme.SamosaTurmeric

const val TAKEIT_UPI_ID = "brijmohan.chaudhari8@okaxis"
const val TAKEIT_UPI_PAYEE_NAME = "Brijmohan Chaudhari"

fun copyUpiIdToClipboard(context: Context, onCopied: () -> Unit) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard != null) {
        clipboard.setPrimaryClip(ClipData.newPlainText("UPI ID", TAKEIT_UPI_ID))
        onCopied()
    }
}

fun launchUpiPaymentIntent(context: Context, amount: Int, note: String): Boolean {
    val encodedName = Uri.encode(TAKEIT_UPI_PAYEE_NAME)
    val encodedNote = Uri.encode(note.ifBlank { "Samosa Party Order" })
    val upiUri = Uri.parse(
        "upi://pay?pa=$TAKEIT_UPI_ID&pn=$encodedName&am=${amount.coerceAtLeast(1)}&cu=INR&tn=$encodedNote"
    )
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, upiUri)
        context.startActivity(Intent.createChooser(intent, "Pay ₹$amount via UPI"))
        true
    }.getOrDefault(false)
}

@Composable
fun UpiQrInlineCard(
    amount: Int,
    orderNote: String,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    TakeIt3DCard(
        containerColor = SamosaCard,
        depthColor = SamosaCardDepth,
        borderColor = SamosaChutney.copy(alpha = 0.55f),
        cornerRadius = 18.dp,
        depth = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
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
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = SamosaChutney,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.upi_qr_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = SamosaEspresso
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SamosaTurmeric,
                    border = BorderStroke(1.dp, SamosaSaffron)
                ) {
                    Text(
                        text = "Pay ₹$amount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = SamosaEspresso,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Image(
                painter = painterResource(R.drawable.img_upi_qr_card),
                contentDescription = stringResource(R.string.upi_qr_content_desc),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .aspectRatio(632f / 704f)
                    .clip(RoundedCornerShape(16.dp))
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SamosaCream,
                border = BorderStroke(1.dp, SamosaBorderWarm),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = TAKEIT_UPI_PAYEE_NAME,
                            style = MaterialTheme.typography.labelSmall,
                            color = SamosaCocoa,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = TAKEIT_UPI_ID,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SamosaEspresso,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(
                        onClick = {
                            copyUpiIdToClipboard(context) {
                                onShowMessage("UPI ID copied: $TAKEIT_UPI_ID")
                            }
                        },
                        modifier = Modifier.testTag("upi_copy_id_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy UPI ID",
                            tint = SamosaCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val launched = launchUpiPaymentIntent(context, amount, orderNote)
                    if (!launched) {
                        onShowMessage("No UPI app found. Scan the QR code or copy UPI ID above.")
                    }
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SamosaChutney),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("upi_open_app_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = SamosaChutney,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Open GPay / PhonePe / Paytm (₹$amount)",
                    color = SamosaChutney,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }

            Text(
                text = stringResource(R.string.upi_qr_verify_hint),
                style = MaterialTheme.typography.labelSmall,
                color = SamosaCocoa,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun UpiQrConfirmDialog(
    amount: Int,
    orderNote: String,
    onDismiss: () -> Unit,
    onConfirmPaid: (utrRef: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var utrRef by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SamosaCard,
        title = {
            Text(
                text = "Scan & Pay ₹$amount",
                fontWeight = FontWeight.ExtraBold,
                color = SamosaEspresso
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UpiQrInlineCard(
                    amount = amount,
                    orderNote = orderNote,
                    onShowMessage = onShowMessage
                )
                OutlinedTextField(
                    value = utrRef,
                    onValueChange = { if (it.length <= 40) utrRef = it.trim() },
                    label = { Text("UTR / Transaction Ref ID (Optional)") },
                    placeholder = { Text("e.g. 435612987654") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upi_utr_input")
                )
                Text(
                    text = "Order will be placed as UPI (Pending Verification) so Admin can confirm your payment.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SamosaCocoa
                )
            }
        },
        confirmButton = {
            TakeIt3DButton(
                onClick = {
                    val cleanedRef = if (utrRef.isNotBlank()) {
                        "UTR:$utrRef"
                    } else {
                        "UPI_QR_${System.currentTimeMillis()}"
                    }
                    onConfirmPaid(cleanedRef)
                },
                containerColor = SamosaCrimson,
                depthColor = SamosaMaroon,
                contentColor = Color.White,
                cornerRadius = 14.dp,
                depth = 3.dp,
                height = 48.dp,
                modifier = Modifier.testTag("upi_confirm_paid_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("I Have Paid • Place Order", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel", color = SamosaCocoa, fontWeight = FontWeight.Bold)
            }
        }
    )
}
