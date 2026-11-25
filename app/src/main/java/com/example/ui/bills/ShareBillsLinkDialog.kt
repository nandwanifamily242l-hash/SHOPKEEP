package com.example.ui.bills

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MAX_SHARED_BILL_ALLOWED_EMAILS
import com.example.data.model.SharedBillLink
import com.example.data.model.parseAllowedEmails
import com.example.ui.components.ShareUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareBillsLinkDialog(
    mySharedLinks: List<SharedBillLink>,
    availableCategories: List<String>,
    totalBillsCount: Int,
    isBusy: Boolean = false,
    initialCategoryScope: String = "All",
    onPublishOrUpdate: (
        existingShareCode: String?,
        title: String,
        allowedEmails: List<String>,
        categoryFilter: String
    ) -> Unit,
    onDeleteLink: (shareCode: String) -> Unit,
    onPreviewInApp: ((shareCode: String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedCode by remember { mutableStateOf(mySharedLinks.firstOrNull()?.shareCode) }
    var isCreatingNew by remember { mutableStateOf(mySharedLinks.isEmpty()) }
    var previousLinkCount by remember { mutableIntStateOf(mySharedLinks.size) }

    LaunchedEffect(mySharedLinks) {
        if (isCreatingNew && mySharedLinks.size > previousLinkCount && mySharedLinks.isNotEmpty()) {
            isCreatingNew = false
            selectedCode = mySharedLinks.first().shareCode
        } else if (!isCreatingNew && selectedCode == null && mySharedLinks.isNotEmpty()) {
            selectedCode = mySharedLinks.first().shareCode
        } else if (selectedCode != null && mySharedLinks.none { it.shareCode.equals(selectedCode, ignoreCase = true) }) {
            selectedCode = mySharedLinks.firstOrNull()?.shareCode
            if (selectedCode == null) isCreatingNew = true
        }
        previousLinkCount = mySharedLinks.size
    }

    val activeLink = if (isCreatingNew) {
        null
    } else {
        mySharedLinks.firstOrNull { it.shareCode.equals(selectedCode, ignoreCase = true) }
    }

    var title by remember(activeLink?.shareCode, isCreatingNew) {
        mutableStateOf(activeLink?.title ?: "My Shop Bills")
    }
    var categoryScope by remember(activeLink?.shareCode, isCreatingNew, initialCategoryScope) {
        mutableStateOf(activeLink?.categoryFilter?.ifBlank { "All" } ?: initialCategoryScope.ifBlank { "All" })
    }
    var allowedEmails by remember(activeLink?.shareCode, activeLink?.allowedEmails, isCreatingNew) {
        mutableStateOf(activeLink?.allowedEmails ?: emptyList())
    }
    var emailInput by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var confirmDeleteLink by remember { mutableStateOf<SharedBillLink?>(null) }

    fun addEmailsFromInput(): Pair<List<String>, Boolean> {
        if (emailInput.isBlank()) {
            emailError = null
            return allowedEmails to true
        }
        val (merged, invalid) = parseAllowedEmails(emailInput, allowedEmails)
        allowedEmails = merged
        return if (invalid.isNotEmpty()) {
            emailError = "Invalid email ID(s): ${invalid.joinToString(", ")}"
            merged to false
        } else {
            emailInput = ""
            emailError = null
            merged to true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("share_bills_link_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Share Bills Link (Email-Restricted)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Only Google accounts matching your listed emails can open",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 510.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (mySharedLinks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        mySharedLinks.forEach { link ->
                            val selected = !isCreatingNew && link.shareCode.equals(activeLink?.shareCode, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    isCreatingNew = false
                                    selectedCode = link.shareCode
                                    emailError = null
                                },
                                label = {
                                    Text(
                                        text = "${link.title} (${link.allowedEmails.size})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("shared_bill_link_tab_${link.shareCode}")
                            )
                        }
                        FilterChip(
                            selected = isCreatingNew,
                            onClick = {
                                isCreatingNew = true
                                emailInput = ""
                                emailError = null
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("New Link") },
                            modifier = Modifier.testTag("new_shared_bill_link_chip")
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Share Link Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_bills_title_input")
                )

                Text(
                    text = "Bills Included (${totalBillsCount} total available)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = categoryScope.equals("All", ignoreCase = true),
                        onClick = { categoryScope = "All" },
                        label = { Text("All Categories") },
                        modifier = Modifier.testTag("share_bills_cat_All")
                    )
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = categoryScope.equals(cat, ignoreCase = true),
                            onClick = { categoryScope = cat },
                            label = { Text(cat) },
                            modifier = Modifier.testTag("share_bills_cat_$cat")
                        )
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Allowed Email IDs",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${allowedEmails.size} / $MAX_SHARED_BILL_ALLOWED_EMAILS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("allowed_emails_count_label")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = {
                            emailInput = it
                            if (emailError != null) emailError = null
                        },
                        label = { Text("Enter email(s) comma/space separated") },
                        placeholder = { Text("partner@gmail.com") },
                        isError = emailError != null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_bills_email_input")
                    )
                    Button(
                        onClick = { addEmailsFromInput() },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("share_bills_add_email_button")
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = "Add email", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                if (emailError != null) {
                    Text(
                        text = emailError ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("share_bills_email_error")
                    )
                }

                if (allowedEmails.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No recipient emails added yet. Add 1 or more Gmail / email IDs above so those people can view these bills (read-only).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("allowed_emails_chip_group"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        allowedEmails.forEach { email ->
                            InputChip(
                                selected = true,
                                onClick = {
                                    allowedEmails = allowedEmails.filterNot { it == email }
                                },
                                label = { Text(email, style = MaterialTheme.typography.labelSmall) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove $email",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .testTag("remove_allowed_email_$email")
                                    )
                                },
                                modifier = Modifier.testTag("allowed_email_chip_$email")
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val (finalEmails, ok) = addEmailsFromInput()
                        if (!ok) return@Button
                        onPublishOrUpdate(
                            activeLink?.shareCode,
                            title,
                            finalEmails,
                            categoryScope
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_bills_publish_button")
                ) {
                    Icon(
                        imageVector = if (activeLink == null) Icons.Rounded.Lock else Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (activeLink == null) {
                            "Create & Publish Bills Link"
                        } else {
                            "Save & Sync Latest Bills"
                        }
                    )
                }

                if (activeLink != null) {
                    val webUrl = ShareUtils.buildBillsLiveWebUrl(context, activeLink.shareCode)
                    val shareMessage = ShareUtils.buildSharedBillsShareMessage(context, activeLink)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PRIVATE BILLS LINK • ${activeLink.shareCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${activeLink.billCount} bills • ${activeLink.articleCount} arts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = webUrl,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("share_bills_url_text")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        ShareUtils.copyToClipboard(context, "Private Bills Link", webUrl)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("copy_bills_web_url_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }
                                OutlinedButton(
                                    onClick = { ShareUtils.openWebUrlInBrowser(context, webUrl) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("open_bills_web_url_button")
                                ) {
                                    Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Web")
                                }
                            }
                            if (onPreviewInApp != null) {
                                OutlinedButton(
                                    onClick = {
                                        onPreviewInApp(activeLink.shareCode)
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("preview_bills_in_app_button")
                                ) {
                                    Icon(Icons.Rounded.FolderShared, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Preview Bills Link in App")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { ShareUtils.shareViaWhatsApp(context, shareMessage) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("share_bills_whatsapp_button")
                                ) {
                                    Text("WhatsApp")
                                }
                                OutlinedButton(
                                    onClick = {
                                        ShareUtils.shareViaEmail(
                                            context = context,
                                            emails = activeLink.allowedEmails,
                                            subject = "ShopKeep Bills: ${activeLink.title}",
                                            body = shareMessage
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("share_bills_email_button")
                                ) {
                                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Email")
                                }
                            }
                            Button(
                                onClick = {
                                    ShareUtils.shareText(
                                        context,
                                        "ShopKeep Bills: ${activeLink.title}",
                                        shareMessage
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_bills_system_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share Link via Apps")
                            }
                            TextButton(
                                onClick = { confirmDeleteLink = activeLink },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delete_bills_link_button")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop Sharing / Delete Link")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )

    confirmDeleteLink?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteLink = null },
            title = { Text("Stop Sharing Bills Link?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Delete \"${target.title}\" (${target.shareCode})? Invited recipients will immediately lose access.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLink(target.shareCode)
                        confirmDeleteLink = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_bills_link_button")
                ) {
                    Text("Delete Link")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteLink = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun SharedWithMeBillsDialog(
    sharedWithMeLinks: List<SharedBillLink>,
    isLoading: Boolean = false,
    onOpenSharedLink: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var codeOrUrlInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("shared_with_me_bills_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.FolderShared,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Shared Bills With Me",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (sharedWithMeLinks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No Bills links have been shared directly with your Google email yet. You can also paste an invited ?bills= link or BILLS-XXXXXX code below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Invited Bills (${sharedWithMeLinks.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    sharedWithMeLinks.forEach { link ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("incoming_shared_bill_${link.shareCode}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = link.title.ifBlank { "Shared Bills" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val ownerLine = link.ownerName.ifBlank { link.ownerEmail }.ifBlank { "Shop Owner" }
                                    Text(
                                        text = "From $ownerLine • ${link.categoryFilter} • ${link.billCount} bills",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        onOpenSharedLink(link.shareCode)
                                        onDismiss()
                                    },
                                    modifier = Modifier.testTag("open_incoming_shared_bill_${link.shareCode}")
                                ) {
                                    Text("View")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Open by Link or Code",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = codeOrUrlInput,
                    onValueChange = { codeOrUrlInput = it },
                    label = { Text("Paste ?bills= URL or BILLS-XXXXXX") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shared_bills_code_input")
                )
                Button(
                    onClick = {
                        if (codeOrUrlInput.isNotBlank()) {
                            onOpenSharedLink(codeOrUrlInput)
                            onDismiss()
                        }
                    },
                    enabled = codeOrUrlInput.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("submit_open_shared_bills_button")
                ) {
                    Text("Open Shared Bills")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
