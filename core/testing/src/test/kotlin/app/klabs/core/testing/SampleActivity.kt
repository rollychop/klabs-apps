package app.klabs.core.testing

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A small app with a form, a dialog and a long list. [content] swaps in a screen with planted faults. */
class SampleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { content() }
            }
        }
    }

    companion object {
        var content: @Composable () -> Unit = { HealthyApp() }
    }
}

@Composable
internal fun HealthyApp() {
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var saved by rememberSaveable { mutableStateOf("") }
    BackHandler(editing) { editing = false }

    Column(Modifier.padding(16.dp)) {
        if (editing) {
            OutlinedTextField(name, { name = it }, label = { Text("Name") })
            Button({ confirming = true }) { Text("Save") }
        } else {
            Text(if (saved.isEmpty()) "No entries yet" else "Saved $saved")
            Button({ editing = true }) { Text("Add entry") }
            TextButton({}) { Text("Dead button") }
            LazyColumn {
                items(60) { Text("Row $it", Modifier.fillMaxWidth().clickable { saved = "row $it" }.padding(12.dp)) }
            }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Save this entry?") },
            confirmButton = {
                TextButton({
                    saved = name
                    confirming = false
                    editing = false
                }) { Text("Confirm") }
            },
        )
    }
}

@Composable
internal fun FaultyScreen() {
    Column(Modifier.padding(16.dp)) {
        TextButton({}) { Text("Neighbour") }
        Box(Modifier.size(20.dp).background(Color.Red).clickable {}.testTag("unlabelled"))
        Text("A line of text that is much too long for one line of a phone", maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Faint 75%", color = Color(0xFFE8E0E8))
    }
}
