package com.earworm.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earworm.app.AppViewModel
import com.earworm.app.Tab

@Composable
fun EarwormRoot(model: AppViewModel) {
    val profile by model.profile.collectAsStateWithLifecycle()
    val session = model.session
    val finished = model.finished
    when {
        session != null -> key(session) { SessionScreen(session, onLeave = model::abandon) }
        finished != null -> ResultScreen(model, finished)
        !profile.onboarded -> WelcomeScreen(model)
        else -> {
            BackHandler(model.tab != Tab.LEARN) { model.open(Tab.LEARN) }
            Column(Modifier.fillMaxSize().background(palette.paper).statusBarsPadding()) {
                Box(Modifier.weight(1f)) {
                    when (model.tab) {
                        Tab.LEARN -> LearnScreen(model, profile)
                        Tab.PRACTICE -> PracticeScreen(model, profile)
                        Tab.SOUNDS -> SoundsScreen(model, profile)
                        Tab.YOU -> YouScreen(model, profile)
                    }
                }
                TabBar(model)
            }
        }
    }
}

@Composable
private fun TabBar(model: AppViewModel) {
    NavigationBar(containerColor = palette.surface, tonalElevation = 0.dp) {
        for (tab in Tab.entries) {
            NavigationBarItem(
                selected = tab == model.tab,
                onClick = { model.open(tab) },
                icon = {
                    val icon = when (tab) {
                        Tab.LEARN -> Icons.Learn
                        Tab.PRACTICE -> Icons.Practice
                        Tab.SOUNDS -> Icons.Sounds
                        Tab.YOU -> Icons.You
                    }
                    Icon(icon, null, Modifier.size(26.dp))
                },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Ink, selectedTextColor = palette.text, indicatorColor = palette.gold,
                    unselectedIconColor = palette.textSoft, unselectedTextColor = palette.textSoft,
                ),
            )
        }
    }
}
