package com.foldmultihub

import android.app.ActivityOptions
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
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

    private fun launch(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) Toast.makeText(this, "Η εφαρμογή δεν είναι διαθέσιμη", Toast.LENGTH_SHORT).show()
        else { intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(intent) }
    }

    private fun launchPair(a: String, b: String) {
        val first = packageManager.getLaunchIntentForPackage(a)
        val second = packageManager.getLaunchIntentForPackage(b)
        if (first == null || second == null) {
            Toast.makeText(this, "Δεν βρέθηκαν και οι δύο εφαρμογές", Toast.LENGTH_SHORT).show()
            return
        }
        // Android may honor LAUNCH_ADJACENT only when the system allows multi-window.
        first.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        second.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        try {
            startActivity(first, ActivityOptions.makeBasic().toBundle())
            startActivity(second, ActivityOptions.makeBasic().toBundle())
        } catch (_: Exception) {
            Toast.makeText(this, "Άνοιξε τη δεύτερη εφαρμογή από τα Πρόσφατα για Split Screen.", Toast.LENGTH_LONG).show()
        }
    }

    private fun enableBubble() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startForegroundService(Intent(this, FloatingBubbleService::class.java))
        Toast.makeText(this, "Το Floating κουμπί ενεργοποιήθηκε", Toast.LENGTH_SHORT).show()
    }

    @Composable
    private fun MultiHubScreen() {
        var tab by remember { mutableStateOf(0) }
        var refresh by remember { mutableIntStateOf(0) }
        var showPicker by remember { mutableStateOf(false) }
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
                            Text("FLOATING • MULTITASKING", fontSize = 10.sp, letterSpacing = 2.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { enableBubble() }) { Icon(Icons.Default.BubbleChart, "Floating bubble") }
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
                                Button(onClick = { enableBubble() }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.BubbleChart, null); Spacer(Modifier.width(6.dp)); Text("Floating") }
                                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Add, null); Text("Προσθήκη") }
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
                                    val f = apps.filter { it.packageName in favorites }
                                    if (f.size < 2) Toast.makeText(this@MainActivity, "Χρειάζονται τουλάχιστον 2 αγαπημένες εφαρμογές", Toast.LENGTH_SHORT).show()
                                    else { data.addWorkspace(Workspace("${f[0].label} + ${f[1].label}", f[0].packageName, f[1].packageName)); refresh++ }
                                }) { Text("Νέος") }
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
                            Text("Floating κουμπί")
                            Text("Η θέση και το μέγεθος προσαρμόζονται από το overlay. Για ενεργοποίηση απαιτείται άδεια εμφάνισης πάνω από άλλες εφαρμογές.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(onClick = { enableBubble() }) { Text("Ενεργοποίηση Floating Bubble") }
                            Text("Σημείωση: Η εκκίνηση σε Split Screen εξαρτάται από την έκδοση Android, τις ρυθμίσεις Samsung και την υποστήριξη κάθε εφαρμογής.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
