package com.dailyquest.app.ui.components

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppLocaleManager
import com.dailyquest.app.ui.theme.DQColors

@Composable
fun LanguageSwitcher(modifier: Modifier = Modifier, tagPrefix: String = "quickLanguage") {
    val context = LocalContext.current
    val current = AppLocaleManager.currentLocaleTag(context)
    var open by remember { mutableStateOf(false) }
    val contentDesc = stringResource(R.string.language_switcher_content_desc)

    androidx.compose.foundation.layout.Box(modifier.testTag("${tagPrefix}Anchor")) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(DQColors.White, CircleShape)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = contentDesc }
                .testTag("${tagPrefix}Button"),
            contentAlignment = Alignment.Center,
        ) {
            DqIcon(R.drawable.ic_globe, 18.dp)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.testTag("${tagPrefix}Menu"),
        ) {
            LanguageMenuItem(
                label = stringResource(R.string.language_option_korean),
                selected = current == "ko",
                tag = "${tagPrefix}Ko",
            ) {
                open = false
                if (current != "ko") {
                    AppLocaleManager.setLocale(context, "ko")
                    (context as? Activity)?.recreate()
                }
            }
            LanguageMenuItem(
                label = stringResource(R.string.language_option_english),
                selected = current == "en",
                tag = "${tagPrefix}En",
            ) {
                open = false
                if (current != "en") {
                    AppLocaleManager.setLocale(context, "en")
                    (context as? Activity)?.recreate()
                }
            }
        }
    }
}

@Composable
private fun LanguageMenuItem(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(label, size = 14f)
                if (selected) Txt("✓", size = 14f, color = DQColors.PrimaryStrong)
            }
        },
        onClick = onClick,
        modifier = Modifier.testTag(tag),
    )
}

@Composable
fun LanguageCoinActions(coinTag: String, switcherTagPrefix: String = "quickLanguage") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LanguageSwitcher(tagPrefix = switcherTagPrefix)
        SessionCoinPill(coinTag)
    }
}
