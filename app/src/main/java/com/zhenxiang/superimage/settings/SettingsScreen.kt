package com.zhenxiang.superimage.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhenxiang.superimage.BuildConfig
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.data.ThemeMode
import com.zhenxiang.superimage.ui.CardSurface
import com.zhenxiang.superimage.ui.ChoiceChip
import com.zhenxiang.superimage.ui.ChoiceRow
import com.zhenxiang.superimage.ui.Hairline
import com.zhenxiang.superimage.ui.SalviaTopBar
import com.zhenxiang.superimage.ui.SectionLabel
import com.zhenxiang.superimage.ui.ValueRow
import com.zhenxiang.superimage.utils.IntentUtils

private const val PROJECT_URL = "https://github.com/SaliSalvia/Salvia-UPSXLR"

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SalviaTopBar(
            title = stringResource(R.string.settings),
            subtitle = stringResource(R.string.app_tagline),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            SectionLabel(stringResource(R.string.theme_title))
            Spacer(Modifier.height(10.dp))
            ChoiceRow {
                ThemeMode.VALUES.forEach { mode ->
                    ChoiceChip(
                        label = stringResource(mode.labelRes),
                        selected = mode == themeMode,
                        modifier = Modifier.weight(1f),
                        onClick = { onThemeModeChange(mode) }
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            SectionLabel(stringResource(R.string.about_section))
            Spacer(Modifier.height(10.dp))
            CardSurface {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    ValueRow(
                        label = stringResource(R.string.version_title),
                        value = BuildConfig.VERSION_NAME
                    )
                    Spacer(Modifier.height(10.dp))
                    Hairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching {
                                    context.startActivity(IntentUtils.openStringUriIntent(PROJECT_URL))
                                }
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.source_code_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.source_code_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.outline_launch_24),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.about_credits),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
