package com.foldmultihub

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

class MainActivity : ComponentActivity() {
    private lateinit var data: AppData
    private var apps by mutableStateOf<List<AppEntry>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        data = AppData(this)
        loadApps()
        setContent { MultiHubScreen() }
    }

    private fun loadApps() {
        val pm = packageManager
        apps = pm.getInstalledApplications(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null && it.packageName != packageName }
            .map { AppEntry(pm.getApplicationLabel(it).toString(), it.packageName, pm.getApplicationIcon(it)) }
            .sortedBy { it.label.lowercase() }
    }

    private fun requestOverlayPermission() {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        startActivity(intent)
    }

    private fun setFloatingEnabled(enabled: Boolean) {
        if (enabled) {
            if (!Settings.canDrawOverlays(this)) {
                requestOverlayPermission()
                Toast.makeText(this, "Επίτρεψε την εμφάνιση πάνω από άλλες εφαρμογές και ενεργοποίησέ το ξανά.", Toast.LENGTH_LONG).show()
                return
            }
            data.setFloatingEnabled(true)
            ContextCompat.startForegroundService(this, Intent(this, FloatingBubbleService::class.java))
        } else {
            data.setFloatingEnabled(false)
            stopService(Intent(this, FloatingBubbleService::class.java))
        }
    }

    private fun launch(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) Toast.makeText(this, "Η εφαρμογή δεν είναι διαθέσιμη", Toast.LENGTH_SHORT).show()
        else { startActivity(intent) }
    }

    private fun launchPair(a: String, b: String) {
        val first = packageManager.getLaunchIntentForPackage(a)
        val second = packageManager.getLaunchIntentForPackage(b)
        if (first == null || second == null) {
            Toast.makeText(this, "Δεν βρέθηκαν και οι δύο εφαρμογές", Toast.LENGTH_SHORT).show()
            return
        }
        // Android/Samsung controls whether the second task can be placed adjacent.
        try {
            startActivity(first)
            second.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
            startActivity(second, ActivityOptions.makeBasic().toBundle())
        } catch (_: Exception) {
            Toast.makeText(this, "Άνοιξε τις Πρόσφατες εφαρμογές και επίλεξε Διαχωρισμένη οθόνη.", Toast.LENGTH_LONG).show()
        }
    }

    @Composable
    private fun MultiHubScreen() {
        var tab by remember { mutableStateOf(0) }
        var refresh by remember { mutableIntStateOf(0) }
        var showPicker by remember { mutableStateOf(false) }
        var menuExpanded by remember { mutableStateOf(false) }
        var showHelp by remember { mutableStateOf(false) }
        var showPairPicker by remember { mutableStateOf(false) }
        var firstPkg by remember { mutableStateOf("") }
        var secondPkg by remember { mutableStateOf("") }
        var firstExpanded by remember { mutableStateOf(false) }
        var secondExpanded by remember { mutableStateOf(false) }
        val favorites = remember(refresh) { data.favorites() }
        val workspaces = remember(refresh) { data.workspaces() }
        val dark = data.theme() != "light"
        val bg = if (dark) Color(0xFF0B1020) else Color(0xFFF3F5FA)
        val panel = if (dark) Color(0xFF171F33) else Color.White
        val accent = Color(0xFF55D8FF)

        MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = accent, background = bg, surface = panel)
            else lightColorScheme(primary = Color(0xFF176B91), background = bg, surface = panel)) {
            Surface(Modifier.fillMaxSize(), color = bg) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("FOLD MULTIHUB", fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                            Text("MULTITASKING • SPLIT SCREEN", fontSize = 10.sp, letterSpacing = 2.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.MoreVert, "Μενού") }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(text = { Text("Οδηγίες διπλής οθόνης") }, onClick = { menuExpanded = false; showHelp = true })
                                DropdownMenuItem(text = { Text("Ρυθμίσεις") }, onClick = { menuExpanded = false; tab = 2 })
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Αγαπημένα", "Workspaces", "Ρυθμίσεις").forEachIndexed { i, label ->
                            FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(label) })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    when (tab) {
                        0 -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Προσθήκη εφαρμογών") }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("Οι εφαρμογές μου", fontWeight = FontWeight.Bold)
                            val favApps = apps.filter { it.packageName in favorites }
                            if (favApps.isEmpty()) Text("Πρόσθεσε εφαρμογές από τη λίστα για γρήγορη πρόσβαση.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 18.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(favApps, key = { it.packageName }) { app ->
                                    AppRow(app, panel, onOpen = { launch(app.packageName) }, onRemove = { data.setFavorite(app.packageName, false); refresh++ })
                                }
                            }
                            if (showPairPicker) {
                                AlertDialog(
                                    onDismissRequest = { showPairPicker = false },
                                    title = { Text("Δημιουργία συνδυασμού") },
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Box {
                                                OutlinedButton(onClick = { firstExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                                    Text("1η εφαρμογή: " + (apps.firstOrNull { it.packageName == firstPkg }?.label ?: "Επιλογή εφαρμογής"))
                                                }
                                                DropdownMenu(expanded = firstExpanded, onDismissRequest = { firstExpanded = false }) {
                                                    apps.forEach { app -> DropdownMenuItem(text = { Text(app.label) }, onClick = { firstPkg = app.packageName; firstExpanded = false }) }
                                                }
                                            }
                                            Box {
                                                OutlinedButton(onClick = { secondExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                                    Text("2η εφαρμογή: " + (apps.firstOrNull { it.packageName == secondPkg }?.label ?: "Επιλογή εφαρμογής"))
                                                }
                                                DropdownMenu(expanded = secondExpanded, onDismissRequest = { secondExpanded = false }) {
                                                    apps.filter { it.packageName != firstPkg }.forEach { app -> DropdownMenuItem(text = { Text(app.label) }, onClick = { secondPkg = app.packageName; secondExpanded = false }) }
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(enabled = firstPkg.isNotBlank() && secondPkg.isNotBlank() && firstPkg != secondPkg, onClick = {
                                            val firstLabel = apps.firstOrNull { it.packageName == firstPkg }?.label ?: "Εφαρμογή 1"
                                            val secondLabel = apps.firstOrNull { it.packageName == secondPkg }?.label ?: "Εφαρμογή 2"
                                            data.addWorkspace(Workspace("$firstLabel + $secondLabel", firstPkg, secondPkg))
                                            refresh++
                                            showPairPicker = false
                                        }) { Text("Αποθήκευση") }
                                    },
                                    dismissButton = { TextButton(onClick = { showPairPicker = false }) { Text("Άκυρο") } }
                                )
                            }
                            if (showHelp) {
                                AlertDialog(
                                    onDismissRequest = { showHelp = false },
                                    title = { Text("Άνοιγμα δύο εφαρμογών μαζί") },
                                    text = {
                                        Text("1. Δημιούργησε έναν συνδυασμό με δύο εφαρμογές στην καρτέλα Workspaces.\n\n2. Πάτησε το ▶ για να δοκιμάσεις την εκκίνηση δίπλα-δίπλα.\n\n3. Αν ανοίξει μόνο μία εφαρμογή: άνοιξε τις Πρόσφατες εφαρμογές, πάτησε το εικονίδιο της πρώτης εφαρμογής και επίλεξε «Άνοιγμα σε προβολή διαχωρισμένης οθόνης» (Open in split screen view). Έπειτα επίλεξε τη δεύτερη εφαρμογή.\n\nΗ δυνατότητα εξαρτάται από το One UI και από το αν κάθε εφαρμογή υποστηρίζει πολλαπλά παράθυρα.")
                                    },
                                    confirmButton = { TextButton(onClick = { showHelp = false }) { Text("Κατάλαβα") } }
                                )
                            }
                            if (showPicker) {
                                AlertDialog(onDismissRequest = { showPicker = false },
                                    title = { Text("Επιλογή εφαρμογών") },
                                    text = {
                                        Column {
                                            var q by remember { mutableStateOf("") }
                                            OutlinedTextField(q, { q = it }, label = { Text("Αναζήτηση") }, singleLine = true)
                                            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                                                items(apps.filter { it.label.contains(q, true) || it.packageName.contains(q, true) }, key = { it.packageName }) { app ->
                                                    val checked = app.packageName in favorites
                                                    Row(Modifier.fillMaxWidth().clickable { data.setFavorite(app.packageName, !checked); refresh++ }.padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        Image(
                                                            bitmap = remember(app.packageName) { app.icon.toBitmap(96, 96).asImageBitmap() },
                                                            contentDescription = app.label,
                                                            modifier = Modifier.size(38.dp)
                                                        )
                                                        Spacer(Modifier.width(12.dp))
                                                        Text(app.label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                                        Checkbox(checked, { data.setFavorite(app.packageName, it); refresh++ })
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = { TextButton(onClick = { showPicker = false; refresh++ }) { Text("Έτοιμο") } })
                            }
                        }
                        1 -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Αποθηκευμένοι συνδυασμοί", fontWeight = FontWeight.Bold)
                                TextButton(onClick = {
                                    firstPkg = ""
                                    secondPkg = ""
                                    showPairPicker = true
                                }) { Text("Νέος συνδυασμός") }
                            }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(workspaces, key = { it.name }) { w ->
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) { Text(w.name, fontWeight = FontWeight.SemiBold); Text("Split Screen • 2 apps", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                            IconButton(onClick = { launchPair(w.first, w.second) }) { Icon(Icons.Default.PlayArrow, "Launch pair") }
                                            IconButton(onClick = { data.removeWorkspace(w.name); refresh++ }) { Icon(Icons.Default.Delete, "Delete") }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Text("Προσαρμογή", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Θέμα εμφάνισης")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = data.theme() == "neon", onClick = { data.setTheme("neon"); refresh++ }, label = { Text("Neon Dark") })
                                FilterChip(selected = data.theme() == "light", onClick = { data.setTheme("light"); refresh++ }, label = { Text("Light") })
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("Τρόπος εμφάνισης", fontWeight = FontWeight.SemiBold)
                            Text("Επίλεξε πώς θέλεις να ανοίγεις το Fold MultiHub.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            var floatingEnabled by remember(refresh) { mutableStateOf(data.floatingEnabled()) }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text("Floating κουμπί")
                                    Text("Εμφάνιση πάνω από άλλες εφαρμογές", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = floatingEnabled, onCheckedChange = { enabled ->
                                    if (enabled && !Settings.canDrawOverlays(this@MainActivity)) {
                                        requestOverlayPermission()
                                        Toast.makeText(this@MainActivity, "Δώσε άδεια εμφάνισης πάνω από άλλες εφαρμογές και δοκίμασε ξανά.", Toast.LENGTH_LONG).show()
                                    } else {
                                        setFloatingEnabled(enabled)
                                        floatingEnabled = enabled
                                        refresh++
                                    }
                                })
                            }
                            Text(if (floatingEnabled) "Ενεργό: Floating κουμπί" else "Ενεργό: Μενού μέσα στην εφαρμογή", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(12.dp))
                            Text("Διπλή οθόνη")
                            Text("Επίλεξε δύο εφαρμογές στην καρτέλα Workspaces και πάτησε Εκκίνηση. Η τελική διάταξη παραθύρων ελέγχεται από το Android και το One UI.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { showHelp = true }) { Text("Οδηγίες Split Screen") }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun AppRow(app: AppEntry, panel: Color, onOpen: () -> Unit, onRemove: () -> Unit) {
        Card(colors = CardDefaults.cardColors(containerColor = panel)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    bitmap = remember(app.packageName) { app.icon.toBitmap(96, 96).asImageBitmap() },
                    contentDescription = app.label,
                    modifier = Modifier.size(42.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(app.label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                IconButton(onClick = onRemove) { Icon(Icons.Default.Close, "Remove favorite") }
            }
        }
    }
}
