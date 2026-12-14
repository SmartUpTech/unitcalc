package net.smartlogic.unitconverter.activity

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import net.smartlogic.unitconverter.R
import net.smartlogic.unitconverter.graphy.compose.theme.GraphyThemeTokens
import net.smartlogic.unitconverter.helper.Preferences
import net.smartlogic.unitconverter.measure.guide.GuideActivity
import net.smartlogic.unitconverter.model.CalculatorCatalog

private val UNIT_GROUPS = listOf(
    Triple(Preferences.PREFS_MEASURE_UNIT_LENGTH, R.string.unit_group_length, R.array.measure_units_length),
    Triple(Preferences.PREFS_MEASURE_UNIT_DISTANCE, R.string.unit_group_distance, R.array.measure_units_distance),
    Triple(Preferences.PREFS_MEASURE_UNIT_AREA, R.string.unit_group_area, R.array.measure_units_area),
    Triple(Preferences.PREFS_MEASURE_UNIT_VOLUME, R.string.unit_group_volume, R.array.measure_units_volume),
    Triple(Preferences.PREFS_MEASURE_UNIT_ANGLE, R.string.unit_group_angle, R.array.measure_units_angle),
    Triple(Preferences.PREFS_MEASURE_UNIT_SOUND, R.string.unit_group_sound, R.array.measure_units_sound),
)

/** Measure group of the Settings list. */
@Composable
internal fun MeasureSettingsSection(preferences: Preferences, onUnits: () -> Unit) {
    val context = LocalContext.current
    var keepOn by remember { mutableStateOf(preferences.isMeasureKeepScreenOn) }
    SettingsSection(R.string.settings_section_measure)
    SettingsRow(stringResource(R.string.settings_measure_units),
        summary = stringResource(R.string.settings_measure_units_summary),
        value = stringResource(R.string.settings_measure_units_value,
            preferences.getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_LENGTH),
            preferences.getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_DISTANCE),
            preferences.getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_AREA)),
        onClick = onUnits)
    SettingsDivider()
    SettingsSwitchRow(stringResource(R.string.settings_keep_screen_on), keepOn) {
        keepOn = it
        preferences.setMeasureKeepScreenOn(it)
    }
    SettingsDivider()
    SettingsRow(stringResource(R.string.settings_level_calibration),
        summary = stringResource(R.string.settings_level_calibration_summary),
        onClick = {
            context.startActivity(Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_TOOL, CalculatorCatalog.ID_LEVEL)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        })
    SettingsDivider()
    SettingsRow(stringResource(R.string.guide_title), summary = stringResource(R.string.settings_guide_summary),
        onClick = { context.startActivity(GuideActivity.all(context)) })
}

/** Units per metric; replaces the Settings list until Back. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MeasureUnitsPage(preferences: Preferences, onBack: () -> Unit) {
    val spacing = GraphyThemeTokens.spacing
    BackHandler(onBack = onBack)
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_measure_units), maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_settings_back),
                            contentDescription = stringResource(R.string.settings_navigate_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                windowInsets = WindowInsets(0, 0, 0, 0),
            )
        },
    ) { inner ->
        Column(Modifier.padding(inner).verticalScroll(rememberScrollState())) {
            UNIT_GROUPS.forEach { (key, title, units) ->
                var selected by remember(key) { mutableStateOf(preferences.getMeasureUnit(key)) }
                Text(stringResource(title), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = spacing.lg, top = spacing.sm))
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    stringArrayResource(units).forEach { unit ->
                        FilterChip(selected = unit == selected,
                            onClick = { selected = unit; preferences.setMeasureUnit(key, unit) },
                            label = { Text(unit) },
                            modifier = Modifier.heightIn(min = dimensionResource(R.dimen.converter_touch_target)))
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = spacing.lg),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            }
            Text(stringResource(R.string.settings_measure_units_note), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(spacing.lg))
        }
    }
}
