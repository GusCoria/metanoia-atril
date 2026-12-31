package io.github.guscoria.metanoiaatril.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.ui.Bird

private const val EMAIL = "metanoia.atril@outlook.com"
private const val REPOSITORY = "GusCoria/metanoia-atril"
private const val PAYPAL = "paypal.me/AtrilApp"

/** Ajustes > Contacto y donaciones (docs/08, M-12). */
@Composable
fun ContactScreen(onBack: () -> Unit) {
    val writeEmail = rememberOpenLink("mailto:$EMAIL", R.string.contact_no_email_app)
    val openRepository = rememberOpenLink("https://github.com/$REPOSITORY", R.string.contact_no_browser)
    val donate = rememberOpenLink("https://$PAYPAL", R.string.contact_no_browser)
    Scaffold(topBar = { SubscreenTopBar(R.string.contact_title, onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Bird(R.drawable.ave_cuervo, 112.dp)
                Text(stringResource(R.string.app_name), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.headlineSmall)
            }
            GroupTitle(stringResource(R.string.contact_section))
            Text(stringResource(R.string.contact_body), Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            SettingsEntry(R.drawable.ic_mail, R.string.contact_email, EMAIL, R.drawable.ic_open_external, writeEmail)
            SettingsEntry(R.drawable.ic_code, R.string.contact_github, REPOSITORY, R.drawable.ic_open_external, openRepository)
            HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            GroupTitle(stringResource(R.string.contact_donations))
            Text(stringResource(R.string.contact_donations_body), Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            Button(onClick = donate, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.contact_donate))
                Icon(painterResource(R.drawable.ic_open_external), contentDescription = null, Modifier.padding(start = 8.dp).size(18.dp))
            }
            Text(
                PAYPAL,
                Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Abre [link] en otra app (Atril no se conecta a nada); si no hay ninguna que pueda, lo dice con [noApp]. */
@Composable
internal fun rememberOpenLink(link: String, @StringRes noApp: Int): () -> Unit {
    val context = LocalContext.current
    return {
        // Con SENDTO, un correo solo lo abren las apps de correo.
        val action = if (link.startsWith("mailto:")) Intent.ACTION_SENDTO else Intent.ACTION_VIEW
        try {
            context.startActivity(Intent(action, link.toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, noApp, Toast.LENGTH_LONG).show()
        }
    }
}
