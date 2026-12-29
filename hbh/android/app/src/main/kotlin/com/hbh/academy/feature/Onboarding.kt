package com.hbh.academy.feature

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hbh.academy.R
import com.hbh.academy.common.*
import com.hbh.data.PreferencesRepository
import com.hbh.design.*
import com.hbh.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(private val prefs: PreferencesRepository, private val clock: Clock) : ViewModel() {
    fun save(p: LearnerProfile, then: () -> Unit) = viewModelScope.launch {
        prefs.saveProfile(p.copy(updatedAt = clock.millis()))
        prefs.edit { it.copy(onboarded = true) }
        then()
    }
}

@Composable
fun Welcome(onStart: () -> Unit, onAccount: () -> Unit) = Screen("", null) {
    Box(Modifier.size(112.dp).clip(RoundedCornerShape(24.dp)).background(Brand.Navy)) { Image(painterResource(com.hbh.design.R.drawable.monogram), null, Modifier.fillMaxSize().padding(8.dp)) }
    Spacer(Modifier.height(8.dp))
    Text("HBH English Academy", style = MaterialTheme.typography.displaySmall)
    Text("Speak with Confidence. Communicate with Excellence.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Text(t(R.string.welcome_body), style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(8.dp))
    PrimaryButton(t(R.string.start), onStart)
    SecondaryButton(t(R.string.have_account), onAccount, Modifier.fillMaxWidth())
    Muted(t(R.string.welcome_local))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceGroup(title: String, options: List<String>, selected: List<String>, multi: Boolean = false, onChange: (List<String>) -> Unit) {
    SectionTitle(title)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> Choice(o, o in selected, { onChange(if (!multi) listOf(o) else if (o in selected) selected - o else selected + o) }) }
    }
}

@Composable
fun OnboardingScreen(onDone: (placement: Boolean) -> Unit, onBack: () -> Unit, vm: OnboardingViewModel = hiltViewModel()) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var occupation by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableStateOf(listOf<String>()) }
    var education by rememberSaveable { mutableStateOf(listOf<String>()) }
    var goals by rememberSaveable { mutableStateOf(listOf<String>()) }
    var hard by rememberSaveable { mutableStateOf(listOf<String>()) }
    var interests by rememberSaveable { mutableStateOf(listOf<String>()) }
    var minutes by rememberSaveable { mutableIntStateOf(30) }
    var accent by rememberSaveable { mutableStateOf("GB") }
    var level by rememberSaveable { mutableStateOf<Cefr?>(null) }
    val back: () -> Unit = { if (step == 0) onBack() else step -= 1 }
    androidx.activity.compose.BackHandler(onBack = back)
    val profile = { LearnerProfile(name.trim(), age.firstOrNull().orEmpty(), occupation.trim(), education.firstOrNull().orEmpty(), goals, hard, interests, minutes, if (minutes >= 60) 20 else if (minutes >= 30) 15 else 10, accent, level) }
    key(step) {
        Screen(t(R.string.onboarding), back) {
            Meter(t(R.string.step_n, step + 1, 4), (step + 1) / 4.0, "")
            when (step) {
                0 -> {
                    Field(name, { name = it }, t(R.string.full_name)); Field(occupation, { occupation = it }, t(R.string.occupation))
                    ChoiceGroup(t(R.string.age_range), stringArrayResource(R.array.ages).toList(), age) { age = it }
                    ChoiceGroup(t(R.string.education), stringArrayResource(R.array.educations).toList(), education) { education = it }
                }
                1 -> ChoiceGroup(t(R.string.objectives), stringArrayResource(R.array.objectives).toList(), goals, true) { goals = it }
                2 -> {
                    ChoiceGroup(t(R.string.difficulties), stringArrayResource(R.array.difficulties).toList(), hard, true) { hard = it }
                    ChoiceGroup(t(R.string.interests), stringArrayResource(R.array.interests).toList(), interests, true) { interests = it }
                }
                3 -> {
                    ChoiceGroup(t(R.string.time_per_day), DailyPlanner.DURATIONS.map { "$it min" }, listOf("$minutes min")) { minutes = it.first().substringBefore(" ").toInt() }
                    val accents = listOf(t(R.string.accent_gb) to "GB", t(R.string.accent_us) to "US")
                    ChoiceGroup(t(R.string.accent), accents.map { it.first }, accents.filter { it.second == accent }.map { it.first }) { s -> accent = accents.first { it.first == s.first() }.second }
                    val levels = Cefr.entries.map { levelName(it) }
                    ChoiceGroup(t(R.string.current_level), levels, listOfNotNull(level?.let { levels[it.ordinal] })) { level = Cefr.entries[levels.indexOf(it.first())] }
                    Muted(t(R.string.level_hint))
                }
            }
            Spacer(Modifier.height(8.dp))
            if (step < 3) PrimaryButton(t(R.string.next), { step++ }, enabled = step != 0 || name.isNotBlank())
            else {
                PrimaryButton(t(R.string.take_placement), { vm.save(profile()) { onDone(true) } })
                SecondaryButton(t(R.string.skip_placement), { vm.save(profile()) { onDone(false) } }, Modifier.fillMaxWidth(), level != null)
            }
        }
    }
}
