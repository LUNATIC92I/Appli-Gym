package com.banaye.gym.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.banaye.data.Registration
import com.banaye.domain.*
import com.banaye.gym.R
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable fun Brand(modifier: Modifier = Modifier, size: Int = 24) = Row(modifier.semantics(true) { contentDescription = "BANAYE GYM" }, verticalAlignment = Alignment.CenterVertically) { Image(painterResource(R.drawable.ic_logo), null, Modifier.size((size * 1.7).dp)); Text(buildAnnotatedString { append("BANAYE "); withStyle(SpanStyle(C.orange)) { append("GYM") } }, style = T.title.copy(fontSize = size.sp, letterSpacing = .5.sp)) }
@Composable fun Slogan(size: Int, modifier: Modifier = Modifier) = Text(buildAnnotatedString { append("BUILD YOUR BODY.\n"); withStyle(SpanStyle(C.orange)) { append("BUILD YOUR MIND.") } }, modifier, style = T.slogan.copy(fontSize = size.sp, lineHeight = (size * .96).sp))

/** Accueil des personnes sans profil ouvert : présentation, connexion et inscription. */
@Composable fun Entry(app: AppViewModel, onboarded: Boolean) {
    var screen by rememberSaveable { mutableStateOf("accueil") }; BackHandler(screen != "accueil") { app.clearError(); screen = "accueil" }; val back = { app.clearError(); screen = "accueil" }
    AnimatedContent(screen, transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(160)) }, label = "entree") { s -> when (s) { "connexion" -> Login(app, back) { app.clearError(); screen = "inscription" }; "inscription" -> Register(app, back); else -> Welcome(app, onboarded, { screen = "inscription" }, { screen = "connexion" }) } }
}
@Composable private fun Welcome(app: AppViewModel, onboarded: Boolean, onRegister: () -> Unit, onLogin: () -> Unit) {
    val busy by app.busy.collectAsStateWithLifecycle(); val error by app.error.collectAsStateWithLifecycle(); val motion = LocalMotion.current; val a = remember { Animatable(if (motion) 0f else 1f) }; LaunchedEffect(Unit) { a.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxSize()) {
        Photo(R.drawable.photo_entree, Modifier.fillMaxSize().graphicsLayer { val k = 1.08f - .08f * a.value; scaleX = k; scaleY = k }, Alignment.TopCenter, 1f, .05f)
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(20.dp), Arrangement.SpaceBetween) {
            Brand(); Column(Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 40 }.padding(top = 200.dp), Arrangement.spacedBy(12.dp)) {
                Slogan(44); Text("Programmes, exercices animés, suivi du corps et nutrition. Tout reste sur votre téléphone, sans connexion.", style = T.body, color = C.white); Spacer(Modifier.height(4.dp))
                Primary("Créer mon profil", Modifier.fillMaxWidth(), onClick = onRegister); Secondary(if (onboarded) "Ouvrir mon profil" else "J'ai déjà un profil", Modifier.fillMaxWidth(), onClick = onLogin)
                Box(Modifier.fillMaxWidth(), Alignment.Center) { LinkText(if (busy) "Préparation du profil de démonstration" else "Essayer avec un profil de démonstration", color = C.soft) { app.demo() } }; error?.let { Text(it, style = T.small, color = C.danger) }
            }
        } }
    }
}
@Composable private fun Login(app: AppViewModel, onBack: () -> Unit, onRegister: () -> Unit) {
    var mail by rememberSaveable { mutableStateOf("") }; var pw by remember { mutableStateOf("") }; val busy by app.busy.collectAsStateWithLifecycle(); val error by app.error.collectAsStateWithLifecycle(); val go = { if (mail.isNotBlank() && pw.isNotEmpty()) app.login(mail, pw) }
    Page("Connexion", onBack) { Scroll { Text("Content de vous revoir", style = T.hero); Text("Les profils sont enregistrés sur ce téléphone uniquement. Un profil créé sur un autre appareil ne peut pas être ouvert ici.", style = T.body)
        Field(mail, { mail = it; app.clearError() }, "Adresse e-mail", keyboard = KeyboardType.Email); Field(pw, { pw = it; app.clearError() }, "Mot de passe", secret = true, error = error, ime = ImeAction.Done, onDone = go)
        Primary("Se connecter", Modifier.fillMaxWidth(), enabled = mail.isNotBlank() && pw.isNotEmpty(), busy = busy, onClick = go); Info("Mot de passe oublié ? Il n'est conservé nulle part en clair et ne peut pas être renvoyé. Il faudra créer un nouveau profil."); LinkText("Créer un profil", onClick = onRegister) } }
}

@Composable private fun Register(app: AppViewModel, onBack: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }; var first by rememberSaveable { mutableStateOf("") }; var last by rememberSaveable { mutableStateOf("") }; var mail by rememberSaveable { mutableStateOf("") }; var pw by rememberSaveable { mutableStateOf("") }
    var birth by rememberSaveable { mutableStateOf<Long?>(null) }; var sex by rememberSaveable { mutableStateOf<Sex?>(null) }; var height by rememberSaveable { mutableStateOf("") }; var weight by rememberSaveable { mutableStateOf("") }; var aim by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf<Level?>(null) }; var goal by rememberSaveable { mutableStateOf<Goal?>(null) }; var activity by rememberSaveable { mutableStateOf(Activity.LIGHT) }; var checked by rememberSaveable { mutableStateOf(false) }
    val busy by app.busy.collectAsStateWithLifecycle(); val error by app.error.collectAsStateWithLifecycle(); val b = birth?.let { LocalDate.ofEpochDay(it) }; fun e(x: String?) = if (checked) x else null
    val eBirth = if (b == null) "Indiquez votre date de naissance." else ChronoUnit.YEARS.between(b, LocalDate.now()).let { if (it in Limits.age) null else "L'application est prévue à partir de 14 ans." }; val eHeight = Validation.number(height, Limits.height, "cm"); val eWeight = Validation.number(weight, Limits.weight, "kg"); val eAim = if (aim.isBlank()) null else Validation.number(aim, Limits.weight, "kg")
    val ok = when (step) { 0 -> Validation.name(first) == null && Validation.name(last) == null && Validation.email(mail) == null && Validation.password(pw) == null; 1 -> eBirth == null && sex != null && eHeight == null && eWeight == null && eAim == null; 2 -> goal != null; else -> level != null }
    val previous: () -> Unit = { app.clearError(); checked = false; if (step > 0) step-- else onBack() }; BackHandler { previous() }
    Page("Créer mon profil", previous, bottom = { Column { error?.let { Text(it, Modifier.padding(bottom = 8.dp), style = T.small, color = C.danger) }; Primary(if (step < 3) "Continuer" else "Créer mon profil", Modifier.fillMaxWidth(), busy = busy) { if (!ok) checked = true else if (step < 3) { checked = false; step++ } else app.register(Registration(mail, pw, first, last, b!!, sex!!, parseNumber(height)!!, parseNumber(weight)!!, level!!, goal!!, activity, parseNumber(aim))) } } }) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp).semantics { contentDescription = "Étape ${step + 1} sur 4" }, Arrangement.spacedBy(6.dp)) { repeat(4) { i -> Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (i <= step) C.orange else C.line)) } }
        AnimatedContent(step, Modifier.weight(1f), transitionSpec = { val k = if (targetState > initialState) 1 else -1; (slideInHorizontally { it / 4 * k } + fadeIn()) togetherWith fadeOut(tween(120)) }, label = "etape") { s -> Column { Scroll { when (s) {
            0 -> { Text("Faisons connaissance", style = T.hero); Field(first, { first = it }, "Prénom", error = e(Validation.name(first)), caps = KeyboardCapitalization.Words); Field(last, { last = it }, "Nom", error = e(Validation.name(last)), caps = KeyboardCapitalization.Words); Field(mail, { mail = it }, "Adresse e-mail", error = e(Validation.email(mail)), keyboard = KeyboardType.Email, help = "Sert d'identifiant sur ce téléphone. Aucun message n'est envoyé."); Field(pw, { pw = it }, "Mot de passe", error = e(Validation.password(pw)), secret = true, ime = ImeAction.Done, help = "8 caractères au moins, avec un chiffre.") }
            1 -> { Text("Vos mesures", style = T.hero); Text("Elles servent à estimer l'IMC et les besoins caloriques.", style = T.body); DateField("Date de naissance", b, error = e(eBirth), max = LocalDate.now().minusYears(14)) { birth = it.toEpochDay() }; Text("Sexe", style = T.label); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Sex.entries.forEach { Chip(it.label, sex == it) { sex = it } } }; e(if (sex == null) "Choisissez une réponse." else null)?.let { Text(it, style = T.small, color = C.danger) }
                NumberField(height, { height = it }, "Taille", "cm", error = e(eHeight)); NumberField(weight, { weight = it }, "Poids actuel", "kg", error = e(eWeight)); NumberField(aim, { aim = it }, "Poids visé (facultatif)", "kg", error = e(eAim), ime = ImeAction.Done) }
            2 -> { Text("Votre objectif", style = T.hero); Goal.entries.forEach { Choice(it.label, it.description, goal == it) { goal = it } }; e(if (goal == null) "Choisissez un objectif." else null)?.let { Text(it, style = T.small, color = C.danger) } }
            else -> { Text("Votre niveau", style = T.hero); Level.entries.forEach { Choice(it.label, "${it.description}. ${it.days} séances par semaine.", level == it) { level = it } }; e(if (level == null) "Choisissez un niveau." else null)?.let { Text(it, style = T.small, color = C.danger) }; Section("Activité au quotidien"); Activity.entries.forEach { Choice(it.label, it.description, activity == it) { activity = it } }; Info("Les calculs de l'application sont des estimations générales. Ils ne remplacent pas l'avis d'un médecin, surtout en cas de maladie, de blessure ou de grossesse.", icon = Icons.Rounded.HealthAndSafety) }
        } } } }
    }
}
