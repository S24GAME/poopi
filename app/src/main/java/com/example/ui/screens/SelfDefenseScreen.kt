package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.ModulesViewModel
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents
import com.google.android.gms.location.LocationServices

@Composable
fun SelfDefenseScreen(
    viewModel: ModulesViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val accents = LocalLifeOsAccents.current
    val contacts by viewModel.safetyContacts.collectAsState()

    var showAddContact by remember { mutableStateOf(false) }
    var sosActive by remember { mutableStateOf(false) }
    var locationNote by remember { mutableStateOf("") }

    val awarenessChecks = remember {
        mutableStateListOf(
            "Identify 2 exits whenever entering a room" to false,
            "Keep phone battery >= 25% before night travel" to false,
            "Share live trip ETA with a trusted contact" to false,
            "Stay alert with low headphone volume outdoors" to false
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                LocationServices.getFusedLocationProviderClient(context).lastLocation
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            locationNote = "Approx GPS: https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
                        }
                    }
            } catch (_: SecurityException) { }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Self Defense & SOS", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Situational Awareness • Escape • Safety • SOS", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showAddContact = true }) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Add Emergency Contact")
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Emergency SOS Card
            item {
                GlassBentoCard(accentColor = accents.rose) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, null, tint = accents.rose, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Emergency SOS Panel", style = MaterialTheme.typography.titleMedium, color = accents.rose, fontWeight = FontWeight.Bold)
                            Text("Quickly dial or message your trusted contacts with optional location.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                sosActive = !sosActive
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                                    != PackageManager.PERMISSION_GRANTED
                                ) {
                                    locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accents.rose)
                        ) {
                            Text(if (sosActive) "Cancel SOS Panel" else "Activate SOS")
                        }
                        OutlinedButton(onClick = {
                            val firstPhone = contacts.firstOrNull()?.phoneNumber ?: "911"
                            val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$firstPhone"))
                            context.startActivity(dial)
                        }) {
                            Icon(Icons.Rounded.Call, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Quick Dial")
                        }
                    }
                    if (sosActive) {
                        Spacer(Modifier.height(8.dp))
                        val smsPhone = contacts.firstOrNull()?.phoneNumber.orEmpty()
                        Button(
                            onClick = {
                                val msg = "EMERGENCY SOS: I need help right now. $locationNote".trim()
                                val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$smsPhone")).apply {
                                    putExtra("sms_body", msg)
                                }
                                context.startActivity(smsIntent)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Send SOS SMS to ${contacts.firstOrNull()?.contactName ?: "Emergency Contact"}")
                        }
                    }
                }
            }

            // Situational Awareness Checklist
            item {
                GlassBentoCard(accentColor = accents.amber) {
                    Text("Situational Awareness Protocol", style = MaterialTheme.typography.titleSmall, color = accents.amber)
                    Spacer(Modifier.height(6.dp))
                    awarenessChecks.forEachIndexed { idx, (label, checked) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { awarenessChecks[idx] = label to it }
                            )
                            Text(label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Escape Techniques & Safety Education
            item {
                GlassBentoCard(accentColor = accents.cyan) {
                    Text("Escape Techniques & Safety Education", style = MaterialTheme.typography.titleSmall, color = accents.cyan)
                    Spacer(Modifier.height(6.dp))
                    Text("1. Wrist-Grab Release: Rotate your wrist toward the attacker's thumb (weakest grip point) and pull back sharply while stepping into a balanced stance.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    Text("2. De-Escalation & Distance: Keep hands visibly raised at chest level (non-threatening guard), use a loud firm voice ('Step back!'), and move toward lit, populated exits.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    Text("3. Escape First: Personal defense prioritizes breaking contact and escaping danger immediately over engaging.", style = MaterialTheme.typography.bodySmall)
                }
            }

            // Emergency Contacts
            item {
                Text("Emergency Contacts (${contacts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (contacts.isEmpty()) {
                item {
                    GlassBentoCard(accentColor = accents.rose) {
                        Text("No emergency contacts added yet. Tap + above to add a trusted person.")
                    }
                }
            } else {
                items(contacts, key = { it.id }) { c ->
                    GlassBentoCard(accentColor = accents.rose) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(c.contactName, style = MaterialTheme.typography.titleMedium)
                                Text("${c.relation} • ${c.phoneNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row {
                                IconButton(onClick = {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.phoneNumber}")))
                                }) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Call Contact", tint = accents.emerald)
                                }
                                IconButton(onClick = { viewModel.deleteSafetyContact(c.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Contact")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddContact) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var relation by remember { mutableStateOf("Family") }
        AlertDialog(
            onDismissRequest = { showAddContact = false },
            title = { Text("Add Emergency Contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") })
                    OutlinedTextField(value = relation, onValueChange = { relation = it }, label = { Text("Relation") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addSafetyContact(name, phone, relation)
                    showAddContact = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddContact = false }) { Text("Cancel") } }
        )
    }
}
