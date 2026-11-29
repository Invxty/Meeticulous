package com.example.meeticulous.ui.user

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.JournalTone
import com.example.meeticulous.viewmodel.ProfileViewModel
import com.example.meeticulous.viewmodel.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Cream = JournalPalette.Cream
private val Accent = JournalPalette.Accent
private val Rose = JournalPalette.Rose
private val Plum = JournalPalette.Plum
private val Blush = JournalPalette.Blush
private val Mauve = JournalPalette.Mauve // sage

private val UsernamePattern = Regex("^[A-Za-z0-9._]{3,20}$")

/** Side length (px) of the saved profile photo. Small enough to live comfortably in a Firestore document. */
private const val PHOTO_SIZE_PX = 320
private const val MAX_ZOOM = 6f

@Composable
fun ProfileScreen(
    onSignOut: () -> Unit,
    onDirtyChange: (Boolean) -> Unit = {},
    onRegisterDiscardAction: ((() -> Unit) -> Unit) = {},
    onRegisterSaveAction: ((() -> Unit) -> Unit) = {},
    vm: ProfileViewModel = viewModel(),
) {
    val profile by vm.profile.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val loadError by vm.error.collectAsState()
    val email by vm.email.collectAsState()

    // Form state. Re-initialised whenever the saved profile changes.
    var firstName by rememberSaveable(profile) { mutableStateOf(profile.firstName) }
    var lastName by rememberSaveable(profile) { mutableStateOf(profile.lastName) }
    var username by rememberSaveable(profile) { mutableStateOf(profile.username) }
    var linkedin by rememberSaveable(profile) { mutableStateOf(profile.linkedin) }
    var instagram by rememberSaveable(profile) { mutableStateOf(profile.instagram) }
    var facebook by rememberSaveable(profile) { mutableStateOf(profile.facebook) }
    var github by rememberSaveable(profile) { mutableStateOf(profile.github) }
    var photo by rememberSaveable(profile) { mutableStateOf(profile.photo) }

    var isEditing by rememberSaveable { mutableStateOf(false) }
    var showEmailDialog by rememberSaveable { mutableStateOf(value = false) }
    var showPasswordDialog by rememberSaveable { mutableStateOf(value = false) }
    var showConfirmDialog by rememberSaveable { mutableStateOf(value = false) }
    var showUnsavedDialog by rememberSaveable { mutableStateOf(false) }
    var showSignOutDialog by rememberSaveable { mutableStateOf(false) }
    var cropUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val edited = UserProfile(
        firstName = firstName.trim(),
        lastName = lastName.trim(),
        username = username.trim(),
        linkedin = linkedin.trim(),
        instagram = instagram.trim(),
        facebook = facebook.trim(),
        github = github.trim(),
        photo = photo
    )
    val dirty = edited != profile
    LaunchedEffect(dirty) { onDirtyChange(dirty) }
    SideEffect {
        onRegisterDiscardAction {
            firstName = profile.firstName
            lastName = profile.lastName
            username = profile.username
            linkedin = profile.linkedin
            instagram = profile.instagram
            facebook = profile.facebook
            github = profile.github
            photo = profile.photo
            isEditing = false
            showUnsavedDialog = false
        }
    }

    // Only fields the user actually edited are validated, so an old empty or invalid value
    // elsewhere on the profile doesn't block saving something unrelated (e.g. a photo).
    val firstNameChanged = firstName.trim() != profile.firstName
    val usernameChanged = username.trim() != profile.username
    val firstNameError = if (firstNameChanged && firstName.isBlank()) "Required" else null
    val usernameError = when {
        !usernameChanged -> null
        username.isBlank() -> "Required"
        !UsernamePattern.matches(username.trim()) -> "3 to 20 letters, numbers, dots or underscores"
        else -> null
    }
    val canSave = dirty && (firstNameError == null) && (usernameError == null)
    // Lets the parent's "unsaved changes" dialog open the same confirm-save flow as the Save bar.
    SideEffect { onRegisterSaveAction { if (canSave) showConfirmDialog = true } }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun toast(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { cropUri = it }
    }
    fun launchPicker() {
        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val initials = remember(profile, email) {
        val letters = listOf(profile.firstName, profile.lastName).mapNotNull { it.trim().firstOrNull() }
        if (letters.isNotEmpty()) letters.joinToString("").uppercase()
        else email.firstOrNull()?.uppercase() ?: "♡"
    }
    val displayName = sequenceOf(profile.firstName, profile.lastName).filter { it.isNotBlank() }.joinToString(" ")
    val photoImage = remember(photo) { decodePhoto(photo) }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    // Starts at the exact color of the top bar so there is no visible seam, then eases into the tints.
                    0f to Cream,
                    0.22f to Plum.light,
                    0.6f to Blush.light,
                    1f to Rose.soft
                )
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = if (dirty) 96.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // ── Cover ────────────────────────────────────────────────────
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(92.dp)) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .shadow(4.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(Rose.light, Rose.mid)))
                            .border(2.dp, Rose.deep, CircleShape)
                            .then(
                                if (photoImage == null) Modifier.stitched(Accent.copy(alpha = 0.7f), corner = 46.dp, inset = 5.dp)
                                else Modifier
                            )
                            .clickable(enabled = isEditing, onClickLabel = "Change profile photo", role = Role.Button) { launchPicker() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (photoImage != null) {
                            Image(
                                bitmap = photoImage,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(initials, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = Ink)
                        }
                    }
                    // Edit badge
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Rose.mid)
                            .border(1.dp, Rose.deep, CircleShape)
                            .clickable(enabled = isEditing, onClickLabel = "Change profile photo", role = Role.Button) { launchPicker() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = Ink, modifier = Modifier.size(16.dp))
                    }
                }
                if (photo.isNotEmpty() && isEditing) {
                    TextButton(onClick = { photo = "" }) {
                        Text("Remove photo", color = InkSoft, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Spacer(Modifier.height(10.dp))
                }
                Text(
                    displayName.ifBlank { "Your profile ✧" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink,
                    textAlign = TextAlign.Center
                )
                if (profile.username.isNotBlank()) {
                    Text("@${profile.username}", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                }
                if (!isEditing) {
                    OutlinedButton(
                        onClick = { isEditing = true },
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, Rose.deep),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Edit profile", color = Ink, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (loadError != null) {
                Text(loadError ?: "", style = MaterialTheme.typography.bodySmall, color = Accent, modifier = Modifier.padding(horizontal = 4.dp))
            }

            if (isLoading) {
                Text("Loading your profile…", style = MaterialTheme.typography.bodyMedium, color = InkSoft, modifier = Modifier.padding(horizontal = 4.dp))
            } else {
                // ── About me ─────────────────────────────────────────────
                CollapsibleFolder(
                    label = "About me",
                    tone = Rose,
                    hasError = firstNameError != null || usernameError != null
                ) {
                    // First and last name share one row, two columns.
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        JournalField(
                            firstName, { firstName = it }, "First name",
                            modifier = Modifier.weight(1f),
                            error = firstNameError,
                            capitalization = KeyboardCapitalization.Words,
                            enabled = isEditing
                        )
                        JournalField(
                            lastName, { lastName = it }, "Last name",
                            modifier = Modifier.weight(1f),
                            capitalization = KeyboardCapitalization.Words,
                            enabled = isEditing
                        )
                    }
                    JournalField(username, { username = it }, "Username", error = usernameError, enabled = isEditing)
                }

                // ── Socials ──────────────────────────────────────────────
                CollapsibleFolder(label = "Socials", tone = Plum) {
                    JournalField(
                        linkedin, { linkedin = it }, label = null,
                        title = "LinkedIn", placeholder = "linkedin.com/in/yourhandle",
                        keyboardType = KeyboardType.Uri,
                        enabled = isEditing
                    )
                    JournalField(
                        instagram, { instagram = it }, label = null,
                        title = "Instagram", placeholder = "https://www.instagram.com/yourhandle",
                        keyboardType = KeyboardType.Uri,
                        enabled = isEditing
                    )
                    JournalField(
                        facebook, { facebook = it }, label = null,
                        title = "Facebook", placeholder = "https://www.facebook.com/yourhandle",
                        keyboardType = KeyboardType.Uri,
                        enabled = isEditing
                    )
                    JournalField(
                        github, { github = it }, label = null,
                        title = "GitHub", placeholder = "https://github.com/yourhandle",
                        keyboardType = KeyboardType.Uri,
                        enabled = isEditing
                    )
                }
            }

            // ── Account ──────────────────────────────────────────────────
            CollapsibleFolder(label = "Account", tone = Mauve) {
                AccountRow("Email", email.ifBlank { "No email on this account" }, vm.hasPassword) { showEmailDialog = true }
                AccountRow("Password", "••••••••", vm.hasPassword) { showPasswordDialog = true }
                if (!vm.hasPassword) {
                    Text(
                        "You signed in without a password, so your email and password are managed by your sign-in provider.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft
                    )
                }
            }

            // ── Sign out ─────────────────────────────────────────────────
            OutlinedButton(
                onClick = { showSignOutDialog = true },
                modifier = Modifier.fillMaxWidth(),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Accent)
            ) { Text("Sign out", color = Ink, fontWeight = FontWeight.Bold) }
        }

        // ── Save bar, only while there are unsaved changes ───────────────
        AnimatedVisibility(visible = dirty && isEditing, modifier = Modifier.align(Alignment.BottomCenter)) {
            val shape = RoundedCornerShape(20.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .shadow(6.dp, shape)
                    .clip(shape)
                    .background(Cream)
                    .border(1.dp, Rose.deep, shape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showConfirmDialog = true },
                    enabled = canSave,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Rose.mid,
                        contentColor = Ink,
                        disabledContainerColor = Rose.soft,
                        disabledContentColor = InkSoft
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Rose.deep)
                ) { Text("Save changes", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { showUnsavedDialog = true },
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Rose.deep),
                    shape = RoundedCornerShape(50)
                ) { Text(
                    "Discard changes",
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                ) }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )
    }

    // ── Photo cropper ────────────────────────────────────────────────────
    cropUri?.let { uri ->
        CropPhotoDialog(
            uri = uri,
            onDismiss = { cropUri = null },
            onCropped = { base64 ->
                photo = base64
                cropUri = null
            }
        ) {
            cropUri = null
            toast("That image could not be opened. Try another one.")
        }
    }

    // ── Confirm changes ──────────────────────────────────────────────────
    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = Cream,
            title = { Text("Save changes?", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = { Text("Your profile will be updated.", style = MaterialTheme.typography.bodyMedium, color = InkSoft) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDialog = false
                        vm.saveProfile(edited) { error ->
                            if (error == null) {
                                isEditing = false
                                toast("Profile saved")
                            } else toast(error)
                        }
                    }
                ) { Text("Save", color = Ink, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Cancel", color = InkSoft) }
            }
        )
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false }, // tap outside / back = keep editing
            containerColor = Cream,
            title = { Text("Unsaved changes", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = { Text("Save your changes before leaving edit mode, or discard them.", color = InkSoft) },
            dismissButton = {
                TextButton(onClick = {
                    firstName = profile.firstName
                    lastName = profile.lastName
                    username = profile.username
                    linkedin = profile.linkedin
                    instagram = profile.instagram
                    facebook = profile.facebook
                    github = profile.github
                    photo = profile.photo
                    isEditing = false
                    showUnsavedDialog = false
                }) { Text("Discard", color = Accent, fontWeight = FontWeight.Bold) }
            },
            confirmButton = {
                TextButton(onClick = { showUnsavedDialog = false; showConfirmDialog = true }) {
                    Text("Save", color = Ink, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = Cream,
            title = { Text("Sign out?", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    if (dirty) "You have unsaved profile changes. Signing out will discard them."
                    else "You can sign back in at any time.",
                    color = InkSoft
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (dirty) {
                        firstName = profile.firstName
                        lastName = profile.lastName
                        username = profile.username
                        linkedin = profile.linkedin
                        instagram = profile.instagram
                        facebook = profile.facebook
                        github = profile.github
                        photo = profile.photo
                        isEditing = false
                    }
                    showSignOutDialog = false
                    onSignOut()
                }) {
                    Text(
                        if (dirty) "Discard & sign out" else "Sign out",
                        color = if (dirty) Accent else Ink,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = { TextButton(onClick = { showSignOutDialog = false }) { Text("Cancel", color = InkSoft) } }
        )
    }

    if (showEmailDialog) {
        ChangeEmailDialog(
            onDismiss = { showEmailDialog = false },
            onSubmit = { newEmail, password, done ->
                vm.changeEmail(newEmail, password) { err ->
                    done(err)
                    if (err == null) toast("Confirmation sent to $newEmail. Your email changes once you confirm it.")
                }
            }
        )
    }
    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSubmit = { current, new, done ->
                vm.changePassword(current, new) { err ->
                    done(err)
                    if (err == null) toast("Password updated")
                }
            }
        )
    }
}

// ───────────────────────── Pieces ─────────────────────────

/**
 * Same look as [DashFolder], but tapping the tab folds the page away.
 * Opens itself again if a field inside it has an error, so a problem is never hidden.
 */
@Composable
private fun CollapsibleFolder(
    label: String,
    tone: JournalTone,
    initiallyExpanded: Boolean = false,
    hasError: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable(label) { mutableStateOf(initiallyExpanded) }
    LaunchedEffect(hasError) { if (hasError) expanded = true }

    val arrow by animateFloatAsState(if (expanded) 180f else 0f, label = "folderArrow")
    val bodyShape = RoundedCornerShape(topStart = 0.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    val tabShape = RoundedCornerShape(
        topStart = 16.dp, topEnd = 16.dp,
        bottomStart = if (expanded) 0.dp else 16.dp,
        bottomEnd = if (expanded) 0.dp else 16.dp
    )

    Column {
        Row(
            Modifier
                .clip(tabShape)
                .background(Brush.verticalGradient(listOf(tone.mid, tone.soft)))
                .clickable(
                    onClickLabel = if (expanded) "Collapse $label" else "Expand $label",
                    role = Role.Button
                ) { expanded = !expanded }
                .padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Ink)
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(20.dp).rotate(arrow)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .shadow(6.dp, bodyShape, ambientColor = Rose.deep.copy(alpha = 0.25f), spotColor = Rose.deep.copy(alpha = 0.25f))
                    .clip(bodyShape)
                    .background(Brush.verticalGradient(listOf(tone.soft, Cream)))
                    .border(1.dp, tone.deep.copy(alpha = 0.55f), bodyShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
private fun journalFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
    disabledTextColor = Ink,
    errorTextColor = Ink,
    focusedContainerColor = Color.White.copy(alpha = 0.8f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.65f),
    disabledContainerColor = Color.White.copy(alpha = 0.65f),
    errorContainerColor = Color.White.copy(alpha = 0.8f),
    focusedBorderColor = Accent,
    unfocusedBorderColor = Rose.deep,
    disabledBorderColor = Rose.deep,
    errorBorderColor = Accent,
    focusedLabelColor = InkSoft,
    unfocusedLabelColor = InkSoft,
    disabledLabelColor = InkSoft,
    errorLabelColor = InkSoft,
    cursorColor = Ink,
    errorCursorColor = Ink,
    focusedPlaceholderColor = InkSoft,
    unfocusedPlaceholderColor = InkSoft
)

@Composable
private fun JournalField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String?,
    modifier: Modifier = Modifier,
    title: String? = null,
    placeholder: String? = null,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    password: Boolean = false,
    enabled: Boolean = true
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Ink,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = { if (it.length <= 100) onValueChange(it) },
            label = label?.let { { Text(it) } },
            placeholder = placeholder?.let { { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
            isError = error != null,
            enabled = enabled,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = journalFieldColors(),
            visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (password) KeyboardType.Password else keyboardType,
                capitalization = capitalization
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (error != null) {
            Text(
                error,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = Accent,
                modifier = Modifier.padding(start = 16.dp, top = 2.dp)
            )
        }
    }
}

@Composable
private fun AccountRow(label: String, value: String, canChange: Boolean, onChange: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = InkSoft)
            Text(value, style = MaterialTheme.typography.bodyLarge, color = Ink)
        }
        if (canChange) {
            Text(
                "Change",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Ink,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.75f))
                    .border(1.dp, Accent, CircleShape)
                    .clickable(onClickLabel = "Change $label", role = Role.Button, onClick = onChange)
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
    }
}

// ───────────────────────── Photo cropping ─────────────────────────

/**
 * Full-screen circular cropper. Drag to move, pinch or use the slider to zoom.
 * "Use photo" returns the cropped square as a Base64 JPEG via [onCropped].
 */
@Composable
private fun CropPhotoDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onCropped: (String) -> Unit,
    onLoadFailed: () -> Unit
) {
    val context = LocalContext.current
    var loaded by remember(uri) { mutableStateOf(value = false) }
    val bitmap by produceState<Bitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) { loadBitmap(context, uri) }
        loaded = true
    }
    LaunchedEffect(loaded, bitmap) { if (loaded && bitmap == null) onLoadFailed() }

    val image: ImageBitmap? = remember(bitmap) { bitmap?.asImageBitmap() }

    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    // Diameter of the crop circle in view pixels.
    val cropSize = min(boxSize.width, boxSize.height) * 0.86f

    /** Scale at which the image's short side exactly fills the crop circle, times the zoom. */
    fun scaleFor(z: Float): Float {
        val b = bitmap ?: return 1f
        if (cropSize <= 0f) return 1f
        return cropSize / min(b.width, b.height) * z
    }

    /** Keeps the crop circle fully inside the image. */
    fun clamp(o: Offset, z: Float): Offset {
        val b = bitmap ?: return o
        val s = scaleFor(z)
        val maxX = max(0f, (b.width * s - cropSize) / 2f)
        val maxY = max(0f, (b.height * s - cropSize) / 2f)
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    fun crop(): String? {
        val b = bitmap ?: return null
        val s = scaleFor(zoom)
        val w = b.width * s
        val h = b.height * s
        val cx = boxSize.width / 2f
        val cy = boxSize.height / 2f
        val imageLeft = cx + offset.x - w / 2f
        val imageTop = cy + offset.y - h / 2f
        val srcSide = cropSize / s
        val left = ((cx - cropSize / 2f - imageLeft) / s).roundToInt().coerceIn(0, b.width - 1)
        val top = ((cy - cropSize / 2f - imageTop) / s).roundToInt().coerceIn(0, b.height - 1)
        val right = (left + srcSide).roundToInt().coerceIn(left + 1, b.width)
        val bottom = (top + srcSide).roundToInt().coerceIn(top + 1, b.height)

        val out = androidx.core.graphics.createBitmap(PHOTO_SIZE_PX, PHOTO_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(
            b,
            android.graphics.Rect(left, top, right, bottom),
            android.graphics.Rect(0, 0, PHOTO_SIZE_PX, PHOTO_SIZE_PX),
            android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        )
        val bytes = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Text(
                "Crop your photo",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                modifier = Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp)
            )
            Text(
                "Drag to move, pinch or use the slider to zoom.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 20.dp, top = 2.dp, end = 20.dp, bottom = 8.dp)
            )

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (image == null) {
                    CircularProgressIndicator(color = Rose.mid)
                } else {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .onSizeChanged { boxSize = it }
                            .pointerInput(bitmap, cropSize) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    val z = (zoom * gestureZoom).coerceIn(1f, MAX_ZOOM)
                                    zoom = z
                                    offset = clamp(offset + pan, z)
                                }
                            }
                    ) {
                        val s = scaleFor(zoom)
                        val w = image.width * s
                        val h = image.height * s
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val topLeft = c + offset - Offset(w / 2f, h / 2f)

                        drawImage(
                            image,
                            dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
                            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                            filterQuality = FilterQuality.Medium
                        )

                        // Dim everything outside the circle.
                        val shade = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(0f, 0f, size.width, size.height))
                            addOval(Rect(c - Offset(cropSize / 2f, cropSize / 2f), Size(cropSize, cropSize)))
                        }
                        drawPath(shade, Color.Black.copy(alpha = 0.6f))
                        drawCircle(Color.White, radius = cropSize / 2f, center = c, style = Stroke(2.dp.toPx()))
                    }
                }
            }

            Slider(
                value = zoom,
                onValueChange = {
                    zoom = it
                    offset = clamp(offset, it)
                },
                valueRange = 1f..MAX_ZOOM,
                enabled = image != null,
                colors = SliderDefaults.colors(
                    thumbColor = Rose.mid,
                    activeTrackColor = Rose.mid,
                    inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                ),
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { crop()?.let(onCropped) },
                    enabled = image != null,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Rose.mid,
                        contentColor = Ink,
                        disabledContainerColor = Rose.soft,
                        disabledContentColor = InkSoft
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Rose.deep)
                ) { Text("Use photo", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/** Decodes the picked image (down-sampled to at most 2048 px) and applies its EXIF rotation. */
private fun loadBitmap(context: Context, uri: Uri, maxSide: Int = 2048): Bitmap? = runCatching {
    val resolver = context.contentResolver

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2

    val decoded = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return@runCatching null

    val orientation = resolver.openInputStream(uri)?.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL

    val matrix = android.graphics.Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
    }
    if (matrix.isIdentity) decoded
    else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
}.getOrNull()

private fun decodePhoto(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

// ───────────────────────── Dialogs ─────────────────────────

@Composable
private fun ChangeEmailDialog(
    onDismiss: () -> Unit,
    onSubmit: (newEmail: String, password: String, done: (String?) -> Unit) -> Unit
) {
    var newEmail by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(value = false) }
    var error by remember { mutableStateOf<String?>(null) }
    val emailValid = Patterns.EMAIL_ADDRESS.matcher(newEmail.trim()).matches()

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = Cream,
        title = { Text("Change email", color = Ink, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "We’ll send a confirmation link to the new address. Your email changes after you confirm it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft
                )
                JournalField(newEmail, { newEmail = it; error = null }, "New email", keyboardType = KeyboardType.Email)
                JournalField(password, { password = it; error = null }, "Current password", password = true)
                if (error != null) {
                    Text(error ?: "", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Accent)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = emailValid && password.isNotEmpty() && !busy,
                onClick = {
                    busy = true
                    onSubmit(newEmail.trim(), password) { err ->
                        busy = false
                        if (err == null) onDismiss() else error = err
                    }
                }
            ) { Text(if (busy) "Sending…" else "Send link", color = Ink, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel", color = InkSoft) }
        }
    )
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSubmit: (current: String, new: String, done: (String?) -> Unit) -> Unit
) {
    var current by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(value = false) }
    var error by remember { mutableStateOf<String?>(null) }

    val tooShort = newPassword.isNotEmpty() && newPassword.length < 6
    val mismatch = confirm.isNotEmpty() && confirm != newPassword
    val valid = current.isNotEmpty() && newPassword.length >= 6 && confirm == newPassword

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = Cream,
        title = { Text("Change password", color = Ink, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                JournalField(current, { current = it; error = null }, "Current password", password = true)
                JournalField(
                    newPassword, { newPassword = it; error = null }, "New password", password = true,
                    error = if (tooShort) "At least 6 characters" else null
                )
                JournalField(
                    confirm, { confirm = it; error = null }, "Confirm new password", password = true,
                    error = if (mismatch) "Passwords don’t match" else null
                )
                if (error != null) {
                    Text(error ?: "", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Accent)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !busy,
                onClick = {
                    busy = true
                    onSubmit(current, newPassword) { err ->
                        busy = false
                        if (err == null) onDismiss() else error = err
                    }
                }
            ) { Text(if (busy) "Saving…" else "Update password", color = Ink, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel", color = InkSoft) }
        }
    )
}