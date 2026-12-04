package app.mirudex.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mirudex.ui.components.MiruCard
import app.mirudex.ui.components.RowDivider
import app.mirudex.ui.components.SectionLabel
import app.mirudex.ui.components.SettingsRow
import app.mirudex.ui.theme.LocalMiruColors

/** TMDB's brand blue, used only inside their attribution block. */
private val TmdbBlue = Color(0xFF01B4E4)

private const val MIT_TEXT = """MIT License

Copyright (c) 2026 Christopher Albuquerque

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE."""

private val DEPENDENCIES = listOf(
    "Kotlin, Coroutines, Serialization" to "Apache 2.0",
    "AndroidX Core, Activity, Lifecycle" to "Apache 2.0",
    "Jetpack Compose, Material 3" to "Apache 2.0",
    "Room" to "Apache 2.0",
    "DataStore" to "Apache 2.0",
    "OkHttp" to "Apache 2.0",
    "Coil" to "Apache 2.0",
)

@Composable
fun LicencesScreen(versionName: String, onBack: () -> Unit) {
    val colors = LocalMiruColors.current
    val uriHandler = LocalUriHandler.current

    Column(modifier = Modifier.fillMaxSize().background(colors.page)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.text,
                )
            }
            Text(
                text = "Licences",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.text,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SectionLabel("MiruDex", Modifier.padding(top = 6.dp)) }
            item {
                MiruCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "MIT Licence",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                        )
                        Text(
                            text = "Version $versionName",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = MIT_TEXT,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            item { SectionLabel("Metadata and artwork", Modifier.padding(top = 14.dp)) }
            item {
                MiruCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(TmdbBlue)
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = "TMDB",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Black,
                                    ),
                                    color = Color.White,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "The Movie Database",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "This product uses the TMDB API but is not endorsed or certified by TMDB. " +
                                "Metadata and artwork are provided by TMDB and cached on this phone for up to " +
                                "six months, in line with their terms.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                    RowDivider()
                    SettingsRow(
                        title = "TMDB terms of use",
                        subtitle = "themoviedb.org/about/terms-of-use",
                        onClick = { uriHandler.openUri("https://www.themoviedb.org/about/terms-of-use") },
                        trailing = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                    RowDivider()
                    SettingsRow(
                        title = "TMDB attribution guide",
                        subtitle = "themoviedb.org/about/logos-attribution",
                        onClick = { uriHandler.openUri("https://www.themoviedb.org/about/logos-attribution") },
                        trailing = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }

            item { SectionLabel("Open source", Modifier.padding(top = 14.dp)) }
            item {
                MiruCard {
                    DEPENDENCIES.forEachIndexed { index, (name, licence) ->
                        if (index > 0) RowDivider()
                        SettingsRow(title = name, detail = licence)
                    }
                }
            }

            item {
                Text(
                    text = "These libraries are used under the Apache License 2.0. Their full texts ship with " +
                        "the source distribution.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                )
            }
        }
    }
}
