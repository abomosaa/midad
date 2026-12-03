package com.example.midad.ui.insights

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.midad.R
import com.example.midad.core.PracticeInsights

@Composable
fun DailyGoalCard(goal: Int, completed: Int, onGoalChange: (Int) -> Unit, onHistory: () -> Unit, modifier: Modifier = Modifier) {
    val progress = PracticeInsights.dailyGoal(goal, completed)
    Card(modifier.fillMaxWidth().testTag("daily_goal_card")) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.insights_daily_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.insights_goal_progress, progress.completed, progress.target), modifier = Modifier.testTag("daily_goal_progress"))
            LinearProgressIndicator(progress = { progress.completed.toFloat() / progress.target }, modifier = Modifier.fillMaxWidth())
            Text(if (progress.isComplete) stringResource(R.string.insights_goal_complete) else stringResource(R.string.insights_goal_remaining, progress.remaining),
                modifier = Modifier.testTag(if (progress.isComplete) "daily_goal_complete" else "daily_goal_remaining"), color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.insights_goal_choose), style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(5, 10, 20).forEach { target ->
                    FilterChip(selected = progress.target == target, onClick = { onGoalChange(target) }, modifier = Modifier.heightIn(min = 48.dp).testTag("daily_goal_$target"),
                        label = { Text(stringResource(R.string.insights_goal_option, target)) })
                }
            }
            Text(stringResource(R.string.insights_goal_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onHistory, modifier = Modifier.heightIn(min = 48.dp).testTag("daily_goal_history")) { Text(stringResource(R.string.insights_open_history)) }
        }
    }
}
