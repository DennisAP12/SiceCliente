package com.example.sicecliente

import android.content.ContentResolver
import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.sicecliente.ui.theme.SiceClienteTheme

class SiceRepository(private val contentResolver: ContentResolver) {
    private val baseUri = "content://com.example.sice.provider"

    fun getCarga(): List<String> {
        return try {
            val list = mutableListOf<String>()
            val uri = Uri.parse("$baseUri/carga_academica")
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val m = cursor.getString(cursor.getColumnIndexOrThrow("materia"))
                    val d = cursor.getString(cursor.getColumnIndexOrThrow("docente"))
                    list.add("Materia: $m\nDocente: $d")
                }
            }
            list.ifEmpty { listOf("La carga está vacía.") }
        } catch (e: Exception) { listOf("Error: ${e.message}") }
    }

    fun getKardex(): List<String> {
        return try {
            val list = mutableListOf<String>()
            val uri = Uri.parse("$baseUri/kardex")
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val m = cursor.getString(cursor.getColumnIndexOrThrow("materia"))
                    val c = cursor.getString(cursor.getColumnIndexOrThrow("calificacion"))
                    list.add("Materia: $m\nNota: $c")
                }
            }
            list.ifEmpty { listOf("El kardex está vacío.") }
        } catch (e: Exception) { listOf("Error: ${e.message}") }
    }

    fun insertMateria(materia: String, docente: String): Boolean {
        return try {
            val uri = Uri.parse("$baseUri/carga_academica")
            val values = ContentValues().apply {
                put("materia", materia); put("docente", docente)
                put("matricula", "2024"); put("clvOficial", "CLI")
                put("grupo", "X"); put("creditos", 5); put("estadoMateria", 1); put("semestre", 1)
            }
            contentResolver.insert(uri, values) != null
        } catch (e: Exception) { false }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = SiceRepository(contentResolver)
        setContent {
            SiceClienteTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SiceClientApp(repository)
                }
            }
        }
    }
}

@Composable
fun SiceClientApp(repository: SiceRepository) {
    val context = LocalContext.current
    var logs by remember { mutableStateOf(listOf("Esperando acciones...")) }
    var materiaInput by remember { mutableStateOf("") }
    var docenteInput by remember { mutableStateOf("") }

    // Regresamos a los nombres originales de permisos
    val permissions = arrayOf(
        "com.example.sice.READ_DATABASE",
        "com.example.sice.WRITE_DATABASE"
    )

    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            pendingAction?.invoke()
        } else {
            Toast.makeText(context, "Permisos denegados por el usuario", Toast.LENGTH_SHORT).show()
        }
        pendingAction = null
    }

    val runWithPermission = { action: () -> Unit ->
        val isGranted = permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

        if (isGranted) {
            action()
        } else {
            pendingAction = action
            launcher.launch(permissions)
        }
    }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        // Título cambiado a "test provider"
        Text(text = "test provider", style = MaterialTheme.typography.headlineMedium)

        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(modifier = Modifier.weight(1f), onClick = {
                runWithPermission { logs = repository.getCarga() }
            }) {
                Text("Ver Carga")
            }
            Button(modifier = Modifier.weight(1f), onClick = {
                runWithPermission { logs = repository.getKardex() }
            }) {
                Text("Ver Kardex")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider()
        
        Text(text = "Nueva Materia:", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        
        OutlinedTextField(value = materiaInput, onValueChange = { materiaInput = it }, label = { Text("Materia") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = docenteInput, onValueChange = { docenteInput = it }, label = { Text("Docente") }, modifier = Modifier.fillMaxWidth())

        Button(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            enabled = materiaInput.isNotBlank() && docenteInput.isNotBlank(),
            onClick = {
                runWithPermission {
                    val success = repository.insertMateria(materiaInput, docenteInput)
                    logs = if (success) listOf("Guardado: $materiaInput") else listOf("Error de permisos")
                    materiaInput = ""; docenteInput = ""
                }
            }
        ) { Text("Guardar en Provider") }

        Text(text = "Resultados:", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(logs) { log ->
                Text(log, modifier = Modifier.fillMaxWidth().clickable {
                    Toast.makeText(context, "Detalle: ${log.take(20)}", Toast.LENGTH_SHORT).show()
                }.padding(vertical = 12.dp))
                HorizontalDivider()
            }
        }
    }
}
