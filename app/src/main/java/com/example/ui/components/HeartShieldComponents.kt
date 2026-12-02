package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DonationCause
import com.example.data.model.DonationRecord
import com.example.security.PaymentInstrumentType
import com.example.ui.viewmodel.CheckoutFeedback
import com.google.firebase.Timestamp
import java.text.DecimalFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

fun formatInrFromCents(cents: Long): String {
    val inLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()
    val formatter = NumberFormat.getCurrencyInstance(inLocale)
    if (formatter is DecimalFormat) {
        val symbols = formatter.decimalFormatSymbols
        symbols.currencySymbol = "₹"
        formatter.decimalFormatSymbols = symbols
    }
    return formatter.format(cents / 100.0)
        .replace("INR", "₹")
        .replace("Rs.", "₹")
        .trim()
}

fun formatTimestamp(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(date)
}

fun buildShareableReceiptText(record: DonationRecord): String {
    val paymentLabel = if (record.paymentMethodBrand.startsWith("UPI")) {
        "${record.paymentMethodBrand} (…${record.cardLast4}) • PIN Verified"
    } else {
        "${record.paymentMethodBrand} •••• ${record.cardLast4}"
    }
    return buildString {
        appendLine("======================================")
        appendLine("SEVAFLOW OFFICIAL DONATION RECEIPT")
        appendLine("======================================")
        appendLine("Receipt ID   : ${record.id}")
        appendLine("Date         : ${formatTimestamp(record.createdAt)}")
        appendLine("Donor        : ${record.donorName} (${record.donorEmail})")
        appendLine("Cause        : ${record.causeTitle}")
        appendLine("Receiver     : ${record.displayReceiverName()}")
        appendLine("Amount       : ${formatInrFromCents(record.amountCents)} (${record.currency})")
        appendLine("Status       : ${record.paymentStatus}")
        appendLine("Payment Mode : $paymentLabel")
        appendLine("Gateway      : ${record.gatewayProvider}")
        appendLine("Gateway Tx   : ${record.gatewayTransactionId}")
        appendLine("Cipher       : ${record.encryptionAlgorithm}")
        appendLine("SHA-256      : ${record.payloadSha256}")
        if (record.dedicationNote.isNotBlank()) {
            appendLine("Dedication   : ${record.dedicationNote}")
        }
        appendLine("======================================")
    }
}

fun shareDonationReceipt(context: Context, record: DonationRecord) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "SevaFlow Donation Receipt - ${record.id}")
        putExtra(Intent.EXTRA_TEXT, buildShareableReceiptText(record))
    }
    val chooser = Intent.createChooser(sendIntent, "Share Donation Receipt")
    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
}

/**
 * Branded SevaFlow rounded emblem tile using the official SevaFlow logo.
 */
@Composable
fun HeartShieldEmblem(
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = com.example.ui.theme.SevaLogoTileBg,
        modifier = modifier,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.img_sevaflow_logo),
            contentDescription = "SevaFlow logo",
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        )
    }
}

@Composable
fun DonationRecordCard(
    record: DonationRecord,
    showDonorIdentity: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("donation_card_${record.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.causeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showDonorIdentity) {
                        Text(
                            text = "${record.donorName} (${record.donorEmail})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = formatTimestamp(record.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInrFromCents(record.amountCents),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = record.paymentStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("donation_receiver_row_${record.id}"),
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = "Receiver or charity",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Receiver / Charity: ${record.displayReceiverName()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Encrypted transaction",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (record.paymentMethodBrand.startsWith("UPI")) {
                            "${record.paymentMethodBrand} • Handle …${record.cardLast4}"
                        } else {
                            "${record.paymentMethodBrand} •••• ${record.cardLast4}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = record.encryptionAlgorithm,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

@Composable
fun EncryptedReceiptDialog(
    record: DonationRecord,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = "Verified encrypted receipt",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(32.dp),
            )
        },
        title = {
            Text(
                text = "Official Donation Receipt",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${formatInrFromCents(record.amountCents)} donated to ${record.causeTitle}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                HorizontalDivider()
                ReceiptLine("Receipt ID", record.id, mono = true)
                ReceiptLine("Donor", "${record.donorName} (${record.donorEmail})")
                ReceiptLine("Cause", record.causeTitle)
                ReceiptLine("Receiver / Charity", record.displayReceiverName())
                ReceiptLine("Status", record.paymentStatus)
                ReceiptLine("Gateway", record.gatewayProvider)
                ReceiptLine("Gateway Tx ID", record.gatewayTransactionId, mono = true)
                ReceiptLine(
                    "Payment",
                    if (record.paymentMethodBrand.startsWith("UPI")) {
                        "${record.paymentMethodBrand} (…${record.cardLast4}) • PIN Verified"
                    } else {
                        "${record.paymentMethodBrand} •••• ${record.cardLast4}"
                    },
                    mono = true,
                )
                ReceiptLine("Cipher", record.encryptionAlgorithm, mono = true)
                ReceiptLine("GCM IV", record.encryptionIv.take(24) + "…", mono = true)
                ReceiptLine("SHA-256 Digest", record.payloadSha256.take(28) + "…", mono = true)
                ReceiptLine("Date", formatTimestamp(record.createdAt))
                if (record.dedicationNote.isNotBlank()) {
                    ReceiptLine("Dedication", record.dedicationNote)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_receipt_button"),
            ) {
                Text("Done")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { shareDonationReceipt(context, record) },
                modifier = Modifier.testTag("dialog_share_receipt_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Receipt")
            }
        },
    )
}

@Composable
private fun ReceiptLine(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (mono) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DonationCheckoutSheet(
    cause: DonationCause,
    defaultHolderName: String,
    hasConfiguredUpiPin: Boolean,
    isLiveGatewayConfigured: Boolean,
    feedback: CheckoutFeedback,
    onOpenSettings: () -> Unit,
    onClearCheckoutError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmitDonation: (
        receiverName: String,
        amountRupees: String,
        instrumentType: PaymentInstrumentType,
        cardholderName: String,
        rawCardNumber: String,
        expiryMmYy: String,
        cvv: String,
        upiId: String,
        upiPin: String,
        dedicationNote: String,
    ) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var receiverName by rememberSaveable(cause.id) { mutableStateOf(cause.organization) }
    var amountText by rememberSaveable { mutableStateOf("500") }
    var instrumentIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = UPI, 1 = Card
    var upiId by rememberSaveable { mutableStateOf("") }
    var upiPin by rememberSaveable { mutableStateOf("") }
    var showUpiPin by rememberSaveable { mutableStateOf(false) }
    var showUpiPinDialog by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    var upiPinError by rememberSaveable { mutableStateOf<String?>(null) }

    var cardholderName by rememberSaveable { mutableStateOf(defaultHolderName) }
    var cardNumber by rememberSaveable { mutableStateOf("") }
    var expiry by rememberSaveable { mutableStateOf("") }
    var cvv by rememberSaveable { mutableStateOf("") }
    var dedicationNote by rememberSaveable { mutableStateOf("") }

    val presets = listOf("100", "250", "500", "1000")
    val upiHandles = listOf("@oksbi", "@okaxis", "@ybl", "@paytm")
    val vpaRegex = Regex("^[a-zA-Z0-9._\\-]{2,64}@[a-zA-Z0-9.\\-]{2,32}$")

    LaunchedEffect(feedback.completedReceipt) {
        if (feedback.completedReceipt != null) {
            showUpiPinDialog = false
            upiPin = ""
            upiPinError = null
        }
    }

    LaunchedEffect(feedback.errorMessage) {
        if (showUpiPinDialog && feedback.errorMessage != null) {
            upiPin = ""
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val receipt = feedback.completedReceipt
            if (receipt != null) {
                // Full Official Donation Receipt View immediately after donation
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("donation_receipt_view"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Donation completed",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(52.dp),
                    )
                    Text(
                        text = "Donation Receipt",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${formatInrFromCents(receipt.amountCents)} paid for ${receipt.causeTitle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "OFFICIAL RECEIPT",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                ) {
                                    Text(
                                        text = receipt.paymentStatus,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            HorizontalDivider()
                            ReceiptLine("Receipt ID", receipt.id, mono = true)
                            ReceiptLine("Donor", "${receipt.donorName} (${receipt.donorEmail})")
                            ReceiptLine("Cause", receipt.causeTitle)
                            ReceiptLine("Receiver / Charity", receipt.displayReceiverName())
                            ReceiptLine("Amount Paid", "${formatInrFromCents(receipt.amountCents)} (${receipt.currency})")
                            ReceiptLine(
                                "Payment Mode",
                                if (receipt.paymentMethodBrand.startsWith("UPI")) {
                                    "${receipt.paymentMethodBrand} (…${receipt.cardLast4}) • PIN Verified"
                                } else {
                                    "${receipt.paymentMethodBrand} •••• ${receipt.cardLast4}"
                                },
                                mono = true,
                            )
                            ReceiptLine("Gateway Ref", receipt.gatewayTransactionId, mono = true)
                            ReceiptLine("Encryption", receipt.encryptionAlgorithm, mono = true)
                            ReceiptLine("SHA-256 Digest", receipt.payloadSha256.take(32) + "…", mono = true)
                            ReceiptLine("Date & Time", formatTimestamp(receipt.createdAt))
                            if (receipt.dedicationNote.isNotBlank()) {
                                ReceiptLine("Dedication", receipt.dedicationNote)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { shareDonationReceipt(context, receipt) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("share_receipt_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Receipt")
                        }
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("checkout_done_button"),
                        ) {
                            Text("Done")
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.EnhancedEncryption,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = "Donate to ${cause.title}",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Receiver / Charity: ${receiverName.trim().ifBlank { cause.organization }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Encryption & Gateway Status Banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isLiveGatewayConfigured) {
                                "Live Stripe TLS 1.3 Gateway + AES-256-GCM encryption active"
                            } else {
                                "AES-256-GCM Hardware Keystore Vault active (add PAYMENT_GATEWAY_KEY in Secrets for live Stripe settlement)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }

                Text(
                    text = "Select Amount (₹ INR)",
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = amountText == preset,
                            onClick = {
                                amountText = preset
                                localError = null
                                onClearCheckoutError()
                            },
                            label = { Text("₹$preset") },
                            modifier = Modifier.testTag("preset_amount_$preset"),
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() || it == '.' }) {
                            amountText = input
                            localError = null
                            onClearCheckoutError()
                        }
                    },
                    label = { Text("Custom Amount (₹ INR)") },
                    prefix = { Text("₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("donation_amount_input"),
                )

                Text(
                    text = "Payment Mode",
                    style = MaterialTheme.typography.labelLarge,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = instrumentIndex == 0,
                        onClick = {
                            instrumentIndex = 0
                            localError = null
                            onClearCheckoutError()
                        },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        icon = {
                            Icon(
                                Icons.Default.AccountBalance,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("method_upi_tab"),
                    ) {
                        Text("UPI", maxLines = 1)
                    }
                    SegmentedButton(
                        selected = instrumentIndex == 1,
                        onClick = {
                            instrumentIndex = 1
                            localError = null
                            onClearCheckoutError()
                        },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        icon = {
                            Icon(
                                Icons.Default.CreditCard,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("method_card_tab"),
                    ) {
                        Text("Card", maxLines = 1)
                    }
                }

                if (instrumentIndex == 0) {
                    if (!hasConfiguredUpiPin) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "UPI PIN Required in Settings",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                                Text(
                                    text = "Entering your PIN is compulsory for UPI donations. Please set your 4 or 6 digit UPI PIN in Settings first.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("go_to_settings_for_pin_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Go to Settings to Set UPI PIN")
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Enter your UPI ID below. When you tap Pay, you must write the UPI PIN you configured in Settings to give ₹.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = {
                            upiId = it.trim()
                            localError = null
                            onClearCheckoutError()
                        },
                        label = { Text("UPI ID (VPA) *") },
                        placeholder = { Text("yourname@oksbi") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upi_id_input"),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        upiHandles.forEach { handle ->
                            FilterChip(
                                selected = upiId.endsWith(handle, ignoreCase = true),
                                onClick = {
                                    val prefix = upiId.substringBefore("@").ifBlank { "donor" }
                                    upiId = "$prefix$handle"
                                    localError = null
                                    onClearCheckoutError()
                                },
                                label = { Text(handle) },
                                modifier = Modifier.testTag("upi_handle_${handle.removePrefix("@")}"),
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = cardholderName,
                        onValueChange = { cardholderName = it },
                        label = { Text("Cardholder Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cardholder_name_input"),
                    )
                    OutlinedTextField(
                        value = cardNumber,
                        onValueChange = { input ->
                            val digits = input.filter { it.isDigit() }.take(19)
                            cardNumber = digits
                        },
                        label = { Text("Card Number (Luhn Validated)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_number_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = expiry,
                            onValueChange = { input ->
                                if (input.length <= 5) expiry = input
                            },
                            label = { Text("MM/YY") },
                            placeholder = { Text("12/28") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("card_expiry_input"),
                        )
                        OutlinedTextField(
                            value = cvv,
                            onValueChange = { input ->
                                cvv = input.filter { it.isDigit() }.take(4)
                            },
                            label = { Text("CVV") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("card_cvv_input"),
                        )
                    }
                }

                OutlinedTextField(
                    value = receiverName,
                    onValueChange = { if (it.length <= 100) receiverName = it },
                    label = { Text("Receiver / Charity Name") },
                    placeholder = { Text(cause.organization) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("receiver_name_input"),
                )

                OutlinedTextField(
                    value = dedicationNote,
                    onValueChange = { if (it.length <= 200) dedicationNote = it },
                    label = { Text("Dedication Note (optional)") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dedication_note_input"),
                )

                val displayError = localError ?: feedback.errorMessage
                if (displayError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = displayError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                val parsedDisplayRupees = amountText.trim().toDoubleOrNull()
                val formattedPayLabel = if (parsedDisplayRupees != null && parsedDisplayRupees > 0) {
                    "Pay ₹${amountText.trim()}"
                } else {
                    "Pay in ₹"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !feedback.isSubmitting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (instrumentIndex == 0) {
                                if (!hasConfiguredUpiPin) {
                                    localError = "Set your compulsory UPI PIN in Settings before paying via UPI."
                                    return@Button
                                }
                                val parsed = amountText.trim().toDoubleOrNull()
                                if (parsed == null || parsed < 1.0 || parsed > 1_000_000.0) {
                                    localError = "Enter a donation amount between ₹1.00 and ₹10,00,000.00."
                                    return@Button
                                }
                                if (!vpaRegex.matches(upiId.trim())) {
                                    localError = "Enter a valid UPI ID (e.g., name@oksbi)."
                                    return@Button
                                }
                                localError = null
                                onClearCheckoutError()
                                upiPin = ""
                                upiPinError = null
                                showUpiPinDialog = true
                            } else {
                                localError = null
                                onClearCheckoutError()
                                onSubmitDonation(
                                    receiverName.trim().ifBlank { cause.organization },
                                    amountText,
                                    PaymentInstrumentType.CARD,
                                    cardholderName,
                                    cardNumber,
                                    expiry,
                                    cvv,
                                    "",
                                    "",
                                    dedicationNote,
                                )
                            }
                        },
                        enabled = !feedback.isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1.5f)
                            .heightIn(min = 50.dp)
                            .testTag("confirm_donation_button"),
                    ) {
                        if (feedback.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (instrumentIndex == 0) "$formattedPayLabel via UPI" else formattedPayLabel)
                        }
                    }
                }
            }
        }
    }

    if (showUpiPinDialog) {
        val parsedAmountCents = Math.round((amountText.trim().toDoubleOrNull() ?: 0.0) * 100.0)
        AlertDialog(
            onDismissRequest = {
                if (!feedback.isSubmitting) {
                    showUpiPinDialog = false
                }
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "UPI PIN verification",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            },
            title = {
                Text(
                    text = "Enter UPI PIN",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag("upi_pin_dialog"),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Paying ${formatInrFromCents(parsedAmountCents)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "To: ${cause.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Receiver / Charity: ${receiverName.trim().ifBlank { cause.organization }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "UPI ID: ${upiId.trim()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = upiPin,
                        onValueChange = { input ->
                            upiPin = input.filter { it.isDigit() }.take(6)
                            upiPinError = null
                            onClearCheckoutError()
                        },
                        label = { Text("UPI PIN (4 or 6 digits) *") },
                        placeholder = { Text("••••••") },
                        visualTransformation = if (showUpiPin) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showUpiPin = !showUpiPin },
                                modifier = Modifier.testTag("toggle_upi_pin_visibility"),
                            ) {
                                Icon(
                                    imageVector = if (showUpiPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showUpiPin) "Hide UPI PIN" else "Show UPI PIN",
                                )
                            }
                        },
                        supportingText = {
                            Text("PIN length: ${upiPin.length}/6 (compulsory)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upi_pin_input"),
                    )

                    val pinDialogError = upiPinError ?: feedback.errorMessage
                    if (pinDialogError != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = pinDialogError,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .testTag("upi_pin_error_message"),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmedPin = upiPin.trim()
                        if (!trimmedPin.all { it.isDigit() } || (trimmedPin.length != 4 && trimmedPin.length != 6)) {
                            upiPinError = "Enter your 4 or 6 digit UPI PIN. Try again."
                            return@Button
                        }
                        upiPinError = null
                        onSubmitDonation(
                            receiverName.trim().ifBlank { cause.organization },
                            amountText,
                            PaymentInstrumentType.UPI,
                            cardholderName,
                            "",
                            "",
                            "",
                            upiId.trim(),
                            trimmedPin,
                            dedicationNote,
                        )
                    },
                    enabled = !feedback.isSubmitting,
                    modifier = Modifier.testTag("confirm_upi_pin_pay_button"),
                ) {
                    if (feedback.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Pay ${formatInrFromCents(parsedAmountCents)}")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUpiPinDialog = false
                        onClearCheckoutError()
                    },
                    enabled = !feedback.isSubmitting,
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}
