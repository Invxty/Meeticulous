package com.example.meeticulous.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.VanillaCream
import com.example.meeticulous.viewmodel.AuthViewModel
import com.example.meeticulous.viewmodel.SessionState

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Title = JournalPalette.Title        // Rosewood
private val Cream = JournalPalette.Cream        // screen background
private val CardFill = JournalPalette.Card      // vanilla
private val Selected = JournalPalette.Rose.fill // blush tint

@Composable
fun SignInScreen(vm: AuthViewModel) {
    val context = LocalContext.current
    var isSignUp by remember { mutableStateOf(false) }
    var asOrganizer by remember { mutableStateOf(false) }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }

    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()
    val message by vm.message.collectAsState()
    val fieldShape = RoundedCornerShape(12.dp)
    val cardShape = RoundedCornerShape(22.dp)


    Box(
        Modifier
            .fillMaxSize()
            .background(Cream)
            .drawBehind {
                // bullet-journal dot grid
                val step = 22.dp.toPx()
                val dot = Title.copy(alpha = 0.14f)
                var y = step / 2
                while (y < size.height) {
                    var x = step / 2
                    while (x < size.width) {
                        drawCircle(dot, radius = 1.4.dp.toPx(), center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Meeticulous",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Title
            )
            Spacer(Modifier.height(4.dp))
            Text(if (isSignUp) "Create your account" else "Sign in to continue", color = InkSoft)
            Spacer(Modifier.height(32.dp))

            // The paper card.
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .shadow(
                        6.dp, cardShape,
                        ambientColor = Title.copy(alpha = 0.2f),
                        spotColor = Title.copy(alpha = 0.2f)
                    )
                    .clip(cardShape)
                    .background(CardFill)
                    .border(1.dp, Title.copy(alpha = 0.25f), cardShape)
                    .drawBehind {
                        // dashed stitching just inside the edge
                        val inset = 7.dp.toPx()
                        drawRoundRect(
                            color = Title.copy(alpha = 0.35f),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(16.dp.toPx()),
                            style = Stroke(
                                width = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(10.dp.toPx(), 7.dp.toPx())
                                )
                            )
                        )
                    }
                    .padding(horizontal = 22.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Two columns: choose which side of the app to enter.
                RoleToggle(organizer = asOrganizer, onChange = { asOrganizer = it })
                Spacer(Modifier.height(8.dp))
                Text(
                    if (asOrganizer) "Create events and manage their program and announcements."
                    else "Join events with a code and follow the program.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))

                if (isSignUp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it; vm.clearError() },
                            label = { Text("First name") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            colors = fieldColors(),
                            shape = fieldShape,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { lastName = it; vm.clearError() },
                            label = { Text("Last name") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            colors = fieldColors(),
                            shape = fieldShape,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = fieldColors(),
                    shape = fieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = Title
                            )
                        }
                    },
                    colors = fieldColors(),
                    shape = fieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isSignUp) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; vm.clearError() },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                                Icon(
                                    imageVector = if (showConfirmPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showConfirmPassword) "Hide password" else "Show password",
                                    tint = Title
                                )
                            }
                        },
                        colors = fieldColors(),
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                error?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
                }
                message?.let{
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
                }
                if (!isSignUp) {
                    TextButton(onClick = { vm.sendPasswordReset(email, context) }) {
                        Text("Forgot password?", color = Title)
                    }
                }

                Spacer(Modifier.height(if (isSignUp) 12.dp else 0.dp))
                Button(
                    onClick = {
                        SessionState.chooseOrganizerMode(asOrganizer)// remember which side was chosen
                        if (isSignUp) vm.signUp(firstName, lastName, email, password, confirmPassword)
                        else vm.signIn(email, password)
                    },
                    enabled = !loading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Title,
                        contentColor = VanillaCream,
                        disabledContainerColor = Title.copy(alpha = 0.35f),
                        disabledContentColor = VanillaCream
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = VanillaCream)
                    } else {
                        Text(if (isSignUp) "Sign up" else "Sign in", fontWeight = FontWeight.Bold)
                    }
                }

                TextButton(onClick = {
                    isSignUp = !isSignUp
                    confirmPassword = ""
                    showPassword = false
                    showConfirmPassword = false
                    vm.clearError()
                    vm.clearMessage()
                }) {
                    Text(
                        if (isSignUp) "Already have an account? Sign in" else "No account? Sign up",
                        color = Title,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** Two equal columns in one rounded bar. The chosen side is filled blush with a Rosewood edge. */
@Composable
private fun RoleToggle(organizer: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Cream)
            .border(1.dp, Title.copy(alpha = 0.3f), shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        RoleOption("Attendee", selected = !organizer, modifier = Modifier.weight(1f)) { onChange(false) }
        RoleOption("Organizer", selected = organizer, modifier = Modifier.weight(1f)) { onChange(true) }
    }
}

@Composable
private fun RoleOption(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) Selected else Color.Transparent)
            .then(if (selected) Modifier.border(1.dp, Title, shape) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Title else InkSoft
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
    focusedContainerColor = CardFill,
    unfocusedContainerColor = CardFill,
    focusedBorderColor = Title,
    unfocusedBorderColor = Title.copy(alpha = 0.35f),
    focusedLabelColor = Title,
    unfocusedLabelColor = InkSoft,
    cursorColor = Title
)