package com.example.midad.ui.shell

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.*
import androidx.navigation.toRoute
import com.example.midad.BuildConfig
import com.example.midad.MidadViewModel
import com.example.midad.HistoryLoadState
import com.example.midad.ui.insights.DailyGoalCard
import com.example.midad.ui.insights.HistoryScreen
import com.example.midad.R
import com.example.midad.core.*
import com.example.midad.data.*
import com.example.midad.reminders.ReminderScheduler
import com.example.midad.ui.practice.*
import com.example.midad.ui.studio.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable object HomeRoute

@Serializable object LibraryRoute

@Serializable object GalleryRoute

@Serializable object SettingsRoute

@Serializable object AuthorRoute

@Serializable data class LessonRoute(val id: String, val review: Boolean = false)

@Serializable data class StudioRoute(val id: String)

@Serializable data class HistoryRoute(val glyphId:String="")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MidadApp(model: MidadViewModel) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val ready by model.settingsReady.collectAsStateWithLifecycle()
    val storageError by model.storageError.collectAsStateWithLifecycle()
    val todayCompleted by model.todayCompleted.collectAsStateWithLifecycle()
    val lifecycleOwner=LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)model.refreshToday()}
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose{lifecycleOwner.lifecycle.removeObserver(observer)}
    }
    val settingsError by model.settingsError.collectAsStateWithLifecycle()
    val content by model.content.collectAsStateWithLifecycle()
    val progress by model.progress.collectAsStateWithLifecycle()
    val lawhas by model.lawhas.collectAsStateWithLifecycle()
    val galleryReady by model.lawhasReady.collectAsStateWithLifecycle()
    val streak by model.streak.collectAsStateWithLifecycle()
    val working by model.working.collectAsStateWithLifecycle()
    val message by model.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val messageText = message?.let { stringResource(it) }
    LaunchedEffect(messageText) {
        messageText?.let {
            snackbar.showSnackbar(it)
            model.message.value = null
        }
    }
    if (!ready) {
        CenterState(R.string.shell_loading)
        return
    }
    if (settingsError) {
        CenterState(R.string.shell_load_error, R.string.shell_retry) {
            model.startSettings()
            model.load()
        }
        return
    }
    if(storageError){CenterState(R.string.shell_storage_error,R.string.shell_retry){model.retryStorage()};return}
    if(!settings.onboardingDone){
        Surface(Modifier.fillMaxSize()){OnboardingScreen(settings){model.completeOnboarding(it)}}
        return
    }
    if(content.loading){CenterState(R.string.shell_loading);return}
    if (content.error || content.templates.isEmpty()) {
        CenterState(R.string.shell_load_error, R.string.shell_retry) { model.load() }
        return
    }
    Surface(Modifier.fillMaxSize()) {
            val nav = rememberNavController()
            val entry by nav.currentBackStackEntryAsState()
            val dest = entry?.destination
            val root =
                dest == null ||
                    dest.hasRoute<HomeRoute>() ||
                    dest.hasRoute<LibraryRoute>() ||
                    dest.hasRoute<GalleryRoute>() ||
                    dest.hasRoute<SettingsRoute>()
            var queue by rememberSaveable { mutableStateOf(emptyList<String>()) }
            var historyOverlay by rememberSaveable { mutableStateOf<String?>(null) }
            fun studio() {
                nav.navigate(StudioRoute(java.util.UUID.randomUUID().toString()))
            }
            Scaffold(
                contentWindowInsets =
                    if (root) ScaffoldDefaults.contentWindowInsets else WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    if (root)
                        NavigationBar {
                            val labels =
                                listOf(
                                    R.string.shell_home,
                                    R.string.shell_library,
                                    R.string.shell_gallery,
                                    R.string.shell_settings,
                                )
                            val active =
                                when {
                                    dest?.hasRoute<LibraryRoute>() == true -> 1
                                    dest?.hasRoute<GalleryRoute>() == true -> 2
                                    dest?.hasRoute<SettingsRoute>() == true -> 3
                                    else -> 0
                                }
                            labels.forEachIndexed { i, label ->
                                NavigationBarItem(
                                    selected = active == i,
                                    onClick = {
                                        val route: Any =
                                            when (i) {
                                                1 -> LibraryRoute
                                                2 -> GalleryRoute
                                                3 -> SettingsRoute
                                                else -> HomeRoute
                                            }
                                        nav.navigate(route) {
                                            popUpTo<HomeRoute> { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { NavGlyph(i) },
                                    label = { Text(stringResource(label), maxLines = 1) },
                                )
                            }
                        }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    NavHost(nav, startDestination = HomeRoute) {
                        composable<HomeRoute> {
                            HomeScreen(
                                settings,
                                content.templates,
                                progress,
                                streak,
                                { script->model.changeSettings{it.copy(selectedScript=script)} },
                                { nav.navigate(LessonRoute(it.glyphId)) },
                                { ids ->
                                    queue = ids
                                    ids.firstOrNull()?.let { nav.navigate(LessonRoute(it, true)) }
                                },
                                { studio() },
                                todayCompleted=todayCompleted,
                                onGoalChange={goal->model.changeSettings{it.copy(dailyGoal=goal)}},
                                onHistory={nav.navigate(HistoryRoute())},
                            )
                        }
                        composable<LibraryRoute> {
                            LibraryScreen(
                                settings,
                                content.templates,
                                progress,
                                { script->model.changeSettings{it.copy(selectedScript=script)} },
                                { nav.navigate(LessonRoute(it.glyphId)) },
                                onFavorite=model::toggleFavorite,
                            )
                        }
                        composable<GalleryRoute> {
                            GalleryScreen(
                                lawhas,
                                onOpen = { nav.navigate(StudioRoute(it.id)) },
                                onNew = { studio() },
                                onDelete = { model.deleteLawha(it.id) },
                            )
                        }
                        composable<SettingsRoute> {
                            SettingsScreen(settings, model) { nav.navigate(AuthorRoute) }
                        }
                        composable<LessonRoute> { back ->
                            val route = back.toRoute<LessonRoute>()
                            val template = content.templates.find { it.glyphId == route.id }
                            if (template == null)
                                CenterState(R.string.shell_load_error, R.string.shell_back) {
                                    nav.popBackStack()
                                }
                            else
                                LessonScreen(
                                    template,
                                    Calibration(settings.noiseFactor),
                                    settings.inputMode == "stylus",
                                    settings.motionEffects,
                                    progress.find { it.glyphId == route.id }?.bestTotal,
                                    onBack = { nav.popBackStack() },
                                    onComplete = { a, f -> model.record(a, f, template.script) },
                                    onNext = {
                                        val ids =
                                            if (route.review) queue
                                            else
                                                content.templates
                                                    .filter { it.script == template.script }
                                                    .map { it.glyphId }
                                        val next = ids.getOrNull(ids.indexOf(route.id) + 1)
                                        if (next == null) nav.popBackStack()
                                        else
                                            nav.navigate(LessonRoute(next, route.review)) {
                                                popUpTo<LessonRoute> { inclusive = true }
                                            }
                                    },
                                    hapticsEnabled = settings.hapticsEnabled,
                                    guideOpacity=settings.guideOpacity,
                                    onGuideOpacityChange={opacity->model.changeSettings{it.copy(guideOpacity=opacity)}},
                                    showGrid=settings.lessonGridEnabled,
                                    onGridChange={show->model.changeSettings{it.copy(lessonGridEnabled=show)}},
                                    fingerCalibration=Calibration(settings.fingerNoiseFactor),
                                    stylusCalibration=Calibration(settings.stylusNoiseFactor),
                                    onHistory={historyOverlay=route.id},
                                )
                        }
                        composable<StudioRoute> { back ->
                            val route = back.toRoute<StudioRoute>()
                            if (!galleryReady) {
                                CenterState(R.string.shell_loading)
                                return@composable
                            }
                            val initial = remember(route.id) { lawhas.find { it.id == route.id } }
                            StudioScreen(
                                initial,
                                onBack = { nav.popBackStack() },
                                onSave = { title, json ->
                                    model.saveLawha(route.id, title, json) {}
                                },
                            )
                        }
                        composable<HistoryRoute>{entry->
                            val route=entry.toRoute<HistoryRoute>()
                            HistoryPanel(model,content.templates,route.glyphId,onBack={nav.popBackStack()},onPractice={nav.navigate(LessonRoute(it))})
                        }
                        composable<AuthorRoute> { AuthorScreen { nav.popBackStack() } }
                    }
                    historyOverlay?.let{id->
                        ModalBottomSheet(onDismissRequest={historyOverlay=null},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
                            Box(Modifier.fillMaxWidth().fillMaxHeight(.92f)){
                                HistoryPanel(model,content.templates,id,onBack={historyOverlay=null},onPractice={historyOverlay=null})
                            }
                        }
                    }
                    if (working)
                        Box(
                            Modifier.fillMaxSize()
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = .35f))
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent(PointerEventPass.Initial)
                                                .changes
                                                .forEach { it.consume() }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                }
            }
    }
}

@Composable
private fun CenterState(message: Int, action: Int? = null, onAction: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (action == null) CircularProgressIndicator()
        Text(stringResource(message), Modifier.padding(16.dp), textAlign = TextAlign.Center)
        action?.let { Button(onAction) { Text(stringResource(it)) } }
    }
}

@Composable
private fun NavGlyph(type: Int) {
    val c = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val s = DrawStroke(2.dp.toPx())
        when (type) {
            0 -> {
                val p =
                    Path().apply {
                        moveTo(w * .1f, h * .45f)
                        lineTo(w * .5f, h * .1f)
                        lineTo(w * .9f, h * .45f)
                        lineTo(w * .9f, h * .9f)
                        lineTo(w * .1f, h * .9f)
                        close()
                    }
                drawPath(p, c, style = s)
            }
            1 ->
                for (x in 0..1) for (y in 0..1) drawRect(
                    c,
                    Offset(w * (.1f + x * .45f), h * (.1f + y * .45f)),
                    androidx.compose.ui.geometry.Size(w * .32f, h * .32f),
                    style = s,
                )
            2 -> {
                drawRect(
                    c,
                    Offset(w * .1f, h * .15f),
                    androidx.compose.ui.geometry.Size(w * .8f, h * .7f),
                    style = s,
                )
                drawLine(c, Offset(w * .1f, h * .75f), Offset(w * .45f, h * .35f), 2.dp.toPx())
                drawLine(c, Offset(w * .45f, h * .35f), Offset(w * .9f, h * .8f), 2.dp.toPx())
                drawCircle(c, w * .07f, Offset(w * .72f, h * .35f))
            }
            else -> {
                drawCircle(c, w * .36f, style = s)
                drawCircle(c, w * .12f, style = s)
            }
        }
    }
}

@Composable
private fun Heading(title: Int, subtitle: Int? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineLarge)
        subtitle?.let {
            Text(stringResource(it), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Scripts(script: String, onChange: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("kufic" to R.string.shell_kufic, "ruqah" to R.string.shell_ruqah).forEach {
            (id, label) ->
            FilterChip(
                script == id,
                { onChange(id) },
                label = { Text(stringResource(label), Modifier.padding(8.dp)) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Stat(label: Int, value: Int, modifier: Modifier) {
    Surface(
        modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.toString(), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun HomeScreen(
    settings: AppSettings,
    all: List<GlyphTemplate>,
    progress: List<GlyphProgressEntity>,
    streak: Int,
    onScript: (String) -> Unit,
    onLesson: (GlyphTemplate) -> Unit,
    onReview: (List<String>) -> Unit,
    onStudio: () -> Unit,
    todayCompleted:Int,
    onGoalChange:(Int)->Unit,
    onHistory:()->Unit,
) {
    val list = all.filter { it.script == settings.selectedScript }
    val p = progress.associateBy { it.glyphId }
    val due =
        list
            .filter {
                p[it.glyphId]?.nextDueAt?.let { t -> t <= System.currentTimeMillis() } == true
            }
            .sortedBy { p[it.glyphId]?.nextDueAt }
    val families = list.filter { it.level == 1 }.groupBy { it.family }.toSortedMap().values.toList()
    val states = progress.associate {
        it.glyphId to ProgressState(it.glyphId, learned = it.learned)
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                )
                AssistChip(onStudio, label = { Text(stringResource(R.string.shell_create)) })
            }
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(28.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(R.string.shell_hero_kicker),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        stringResource(R.string.shell_hero),
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(stringResource(R.string.tagline))
                    Button(
                        onClick = {
                            list.firstOrNull { p[it.glyphId]?.learned != true }?.let(onLesson)
                        },
                    ) {
                        Text(stringResource(R.string.shell_continue))
                    }
                }
            }
        }
        item { DailyGoalCard(settings.dailyGoal,todayCompleted,onGoalChange,onHistory) }
        item { Scripts(settings.selectedScript, onScript) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(
                    R.string.shell_practiced,
                    list.count { p[it.glyphId] != null },
                    Modifier.weight(1f),
                )
                Stat(
                    R.string.shell_mastered,
                    list.count { p[it.glyphId]?.learned == true },
                    Modifier.weight(1f),
                )
                Stat(R.string.shell_due, due.size, Modifier.weight(1f))
            }
        }
        item {
            if (due.isNotEmpty())
                ElevatedCard(onClick = { onReview(due.map { it.glyphId }) }) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text(
                            stringResource(R.string.shell_review_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(stringResource(R.string.shell_review_count, due.size))
                    }
                }
            else
                OutlinedCard {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text(
                            stringResource(R.string.shell_review_empty),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            stringResource(R.string.shell_review_explanation),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
        }
        item {
            Text(
                stringResource(R.string.shell_journey),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                "$streak " + stringResource(R.string.shell_streak),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        items((0..4).toList()) { level ->
            val group = list.filter { it.level == level }
            OutlinedCard(
                onClick = {
                    if (level == 4) onStudio()
                    else
                        group.firstOrNull { p[it.glyphId]?.learned != true }?.let(onLesson)
                            ?: group.firstOrNull()?.let(onLesson)
                },
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            (level + 1).toString(),
                            Modifier.padding(15.dp),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(
                                listOf(
                                    R.string.shell_level0,
                                    R.string.shell_level1,
                                    R.string.shell_level2,
                                    R.string.shell_level3,
                                    R.string.shell_level4,
                                )[level],
                            ),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (group.isNotEmpty()) {
                            Text(
                                stringResource(R.string.shell_lesson_count, group.size),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            LinearProgressIndicator(
                                progress = {
                                    group.count { p[it.glyphId]?.learned == true }.toFloat() /
                                        group.size
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                        } else Text(stringResource(R.string.shell_create_freely))
                    }
                }
            }
        }
        item {
            Text(
                stringResource(R.string.shell_mastery_note),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        items(families.indices.toList()) { index ->
            val group = families[index]
            val open =
                ReviewScheduler.familyUnlocked(
                    index,
                    families.map { g -> g.map { it.glyphId } },
                    states,
                )
            OutlinedCard(
                onClick = {
                    group.firstOrNull { p[it.glyphId]?.learned != true }?.let(onLesson)
                        ?: group.firstOrNull()?.let(onLesson)
                },
                enabled = open,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        group.joinToString(" ") { it.letter },
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(
                            if (open) R.string.shell_family_open else R.string.shell_family_locked,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        item {
            Text(
                stringResource(R.string.practice_guide_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LibraryScreen(settings:AppSettings,all:List<GlyphTemplate>,progress:List<GlyphProgressEntity>,onScript:(String)->Unit,onLesson:(GlyphTemplate)->Unit,onFavorite:(String)->Unit){
    var level by rememberSaveable{mutableIntStateOf(1)}
    var query by rememberSaveable{mutableStateOf("")}
    var favoritesOnly by rememberSaveable{mutableStateOf(false)}
    val list=all.filter{it.script==settings.selectedScript&&(level<0||it.level==level)&&(!favoritesOnly||it.glyphId in settings.favoriteGlyphIds)&&PracticeInsights.matchesGlyph(it,query)}
    val p=progress.associateBy{it.glyphId}
    Column(Modifier.fillMaxSize().padding(horizontal=24.dp)){
        Heading(R.string.shell_library,R.string.shell_library_subtitle)
        Scripts(settings.selectedScript,onScript)
        OutlinedTextField(query,{query=it.take(80);if(it.isNotBlank())level=-1},modifier=Modifier.fillMaxWidth().testTag("library_search"),singleLine=true,label={Text(stringResource(R.string.shell_search))},trailingIcon={if(query.isNotEmpty())TextButton(onClick={query=""}){Text(stringResource(R.string.shell_clear))}})
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilterChip(favoritesOnly,{favoritesOnly=!favoritesOnly;if(favoritesOnly)level=-1},label={Text(stringResource(R.string.shell_favorites))},modifier=Modifier.testTag("library_favorites"))
            FilterChip(level==-1,{level=-1},label={Text(stringResource(R.string.shell_all))})
            listOf(R.string.shell_drills,R.string.shell_letters,R.string.shell_forms,R.string.shell_words).forEachIndexed{i,label->FilterChip(level==i,{level=i},label={Text(stringResource(label))})}
        }
        if(list.isEmpty()){
            Column(Modifier.fillMaxWidth().padding(vertical=32.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Text(stringResource(if(favoritesOnly)R.string.shell_no_favorites else R.string.shell_no_matches),textAlign=TextAlign.Center)
                TextButton(onClick={query="";favoritesOnly=false;level=1}){Text(stringResource(R.string.shell_reset_filters))}
            }
        }else LazyVerticalGrid(GridCells.Adaptive(110.dp),contentPadding=PaddingValues(bottom=24.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            items(list,key={it.glyphId}){g->
                val favorite=g.glyphId in settings.favoriteGlyphIds
                val favoriteDescription=stringResource(if(favorite)R.string.shell_remove_favorite else R.string.shell_add_favorite,g.letter)
                OutlinedCard(onClick={onLesson(g)},modifier=Modifier.testTag("glyph_${g.glyphId}")){
                    Column(Modifier.fillMaxWidth().padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        IconToggleButton(favorite,{onFavorite(g.glyphId)},modifier=Modifier.align(Alignment.End).testTag("favorite_${g.glyphId}").semantics{contentDescription=favoriteDescription}){
                            Text(stringResource(if(favorite)R.string.shell_star_filled else R.string.shell_star_outline),color=MaterialTheme.colorScheme.secondary,fontSize=22.sp)
                        }
                        Text(g.letter,fontFamily=FontFamily(Font(if(g.script=="ruqah")R.font.aref_ruqaa else R.font.reem_kufi)),fontSize=36.sp,modifier=Modifier.heightIn(min=65.dp),maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(stringResource(when(g.form){"initial"->R.string.shell_initial;"medial"->R.string.shell_medial;"final"->R.string.shell_final;"word"->R.string.shell_word;"drill"->R.string.shell_drill;else->R.string.shell_isolated}),style=MaterialTheme.typography.labelSmall)
                        Text(stringResource(if(p[g.glyphId]?.learned==true)R.string.shell_learned else if(p[g.glyphId]!=null)R.string.shell_in_progress else R.string.shell_new),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                        p[g.glyphId]?.let{value->LinearProgressIndicator(progress={value.bestTotal},modifier=Modifier.fillMaxWidth().padding(top=8.dp))}
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryPanel(model:MidadViewModel,templates:List<GlyphTemplate>,glyphId:String,onBack:()->Unit,onPractice:(String)->Unit){
    val settings by model.settings.collectAsStateWithLifecycle()
    var retry by rememberSaveable(glyphId){mutableIntStateOf(0)}
    val flow=remember(model,glyphId,retry){model.historyFor(glyphId)}
    val history by flow.collectAsStateWithLifecycle(initialValue=HistoryLoadState())
    HistoryScreen(templates,history.rows,glyphId.ifBlank{null},loading=history.loading,onBack=onBack,onPractice=onPractice,error=history.error,onRetry={retry++},language=settings.language)
}

@Composable
private fun OnboardingScreen(initial: AppSettings, onDone: (AppSettings) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var script by rememberSaveable { mutableStateOf(initial.selectedScript) }
    var stylus by rememberSaveable { mutableStateOf(initial.inputMode == "stylus") }
    var cal by remember { mutableIntStateOf(0) }
    var sample by remember { mutableStateOf(emptyList<Stroke>()) }
    var samples by remember { mutableStateOf(emptyList<Stroke>()) }
    var calibrationTool by remember{mutableStateOf<InputTool?>(null)}
    var toolMismatch by remember{mutableStateOf(false)}
    Column(
        Modifier.fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        LinearProgressIndicator(progress = { (step + 1) / 3f }, modifier = Modifier.fillMaxWidth())
        when (step) {
            0 -> {
                Spacer(Modifier.height(32.dp))
                Text(
                    stringResource(R.string.shell_welcome),
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    stringResource(R.string.offline_message),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(stringResource(R.string.shell_onboarding_note))
                Text(stringResource(R.string.practice_guide_notice))
                Button(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.start_learning))
                }
            }
            1 -> {
                Text(
                    stringResource(R.string.shell_choose_script),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Scripts(script) { script = it }
                Text(
                    stringResource(R.string.shell_input_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                FilterChip(
                    !stylus,
                    { stylus = false },
                    label = {
                        Text(stringResource(R.string.shell_input_all), Modifier.padding(8.dp))
                    },
                )
                FilterChip(
                    stylus,
                    { stylus = true },
                    label = {
                        Text(stringResource(R.string.shell_input_stylus), Modifier.padding(8.dp))
                    },
                )
                Text(stringResource(R.string.shell_input_note))
                Button(onClick = { step = 2 }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.shell_calibrate))
                }
                TextButton(onClick = { step = 0 }) { Text(stringResource(R.string.shell_back)) }
            }
            else -> {
                Text(
                    stringResource(R.string.shell_calibrate),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    stringResource(
                        listOf(
                            R.string.shell_cal_line,
                            R.string.shell_cal_circle,
                            R.string.shell_cal_zigzag,
                        )[cal],
                    ),
                )
                InkCanvas(
                    sample,
                    { stroke ->
                        if(calibrationTool==null)calibrationTool=stroke.tool
                        if(stroke.tool==calibrationTool){sample=sample+stroke;toolMismatch=false}else toolMismatch=true
                    },
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    logicalWidth = 1000f,
                    logicalHeight = 1000f,
                    nibWidth = 10f,
                    stylusOnly = stylus,
                )
                if(toolMismatch)Text(stringResource(R.string.shell_cal_tool_mismatch),color=MaterialTheme.colorScheme.error)
                Text(stringResource(R.string.shell_cal_progress, cal + 1))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { sample = emptyList() }) {
                        Text(stringResource(R.string.shell_clear))
                    }
                    Button(
                        enabled = sample.any { it.points.size >= 8 },
                        onClick = {
                            val one=Stroke(sample.flatMap{it.points},tool=sample.firstOrNull()?.tool?:InputTool.FINGER)
                            if (cal < 2) {
                                samples = samples + one
                                sample = emptyList()
                                cal++
                            } else {
                                val measure =
                                    CalibrationEstimator.fromSamples(samples[0], samples[1], one)
                                onDone(
                                    initial.copy(
                                        selectedScript = script,
                                        inputMode = if (stylus) "stylus" else "all",
                                        noiseFactor = measure.noiseFactor,
                                        fingerNoiseFactor=if(calibrationTool==InputTool.FINGER)measure.noiseFactor else initial.fingerNoiseFactor,
                                        stylusNoiseFactor=if(calibrationTool==InputTool.STYLUS)measure.noiseFactor else initial.stylusNoiseFactor,
                                    ),
                                )
                            }
                        },
                    ) {
                        Text(
                            stringResource(
                                if (cal == 2) R.string.shell_finish else R.string.shell_next,
                            ),
                        )
                    }
                }
                TextButton(
                    onClick = {
                        onDone(
                            initial.copy(
                                selectedScript = script,
                                inputMode = if (stylus) "stylus" else "all",
                            ),
                        )
                    },
                ) {
                    Text(stringResource(R.string.shell_cal_skip))
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(settings: AppSettings, model: MidadViewModel, onAuthor: () -> Unit) {
    val context = LocalContext.current
    var erase by remember { mutableStateOf(false) }
    var restore by remember { mutableStateOf(false) }
    var licenses by remember { mutableStateOf(false) }
    var recalibrate by remember { mutableStateOf(false) }
    val create =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) {
            it?.let(model::backup)
        }
    val open =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            it?.let(model::restore)
        }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            model.changeSettings{it.copy(dailyReminder=ok)}
            ReminderScheduler(context).schedule(ok)
        }
    if (recalibrate) {
        OnboardingScreen(settings) {
            model.completeOnboarding(it)
            recalibrate = false
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Heading(R.string.shell_settings, R.string.shell_settings_subtitle) }
        item {
            SettingGroup(R.string.shell_language) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("ar" to R.string.shell_arabic, "en" to R.string.shell_english).forEach {
                        (id, label) ->
                        FilterChip(
                            settings.language == id,
                            { model.changeSettings{it.copy(language=id)} },
                            label = { Text(stringResource(label), Modifier.padding(6.dp)) },
                        )
                    }
                }
            }
        }
        item {
            SettingGroup(R.string.shell_theme) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                            "system" to R.string.shell_system,
                            "light" to R.string.shell_light,
                            "dark" to R.string.shell_dark,
                        )
                        .forEach { (id, label) ->
                            FilterChip(
                                settings.theme == id,
                                { model.changeSettings{it.copy(theme=id)} },
                                label = { Text(stringResource(label)) },
                            )
                        }
                }
            }
        }
        item {
            SettingGroup(R.string.shell_input_title) {
                SettingSwitch(R.string.shell_stylus_only, settings.inputMode == "stylus") {
                    val mode=if(it)"stylus" else "all";model.changeSettings{it.copy(inputMode=mode)}
                }
                OutlinedButton(onClick = { recalibrate = true }) {
                    Text(stringResource(R.string.shell_calibrate))
                }
            }
        }
        item {
            SettingGroup(R.string.shell_preferences) {
                SettingSwitch(R.string.shell_motion, settings.motionEffects) {
                    val enabled=it;model.changeSettings{it.copy(motionEffects=enabled)}
                }
                SettingSwitch(R.string.shell_haptics, settings.hapticsEnabled) {
                    val enabled=it;model.changeSettings{it.copy(hapticsEnabled=enabled)}
                }
                SettingSwitch(R.string.shell_reminder, settings.dailyReminder) { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= 33)
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else {
                        model.changeSettings{it.copy(dailyReminder=enabled)}
                        ReminderScheduler(context).schedule(enabled)
                    }
                }
                Text(
                    stringResource(R.string.shell_reminder_note),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        item {
            SettingGroup(R.string.shell_data) {
                OutlinedButton(
                    onClick = { create.launch("midad-backup.json") },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.shell_backup))
                }
                OutlinedButton(onClick = { restore = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.shell_restore))
                }
                TextButton(onClick = { erase = true }) {
                    Text(
                        stringResource(R.string.shell_delete_all),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        item {
            SettingGroup(R.string.shell_about) {
                Text(stringResource(R.string.shell_about_text))
                Text(
                    stringResource(R.string.practice_guide_notice),
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { licenses = true }) {
                    Text(stringResource(R.string.shell_licenses))
                }
                if (BuildConfig.DEBUG)
                    OutlinedButton(onClick = onAuthor) {
                        Text(stringResource(R.string.shell_author))
                    }
                Text(stringResource(R.string.shell_version, BuildConfig.VERSION_NAME))
            }
        }
    }
    if (erase)
        AlertDialog(
            onDismissRequest = { erase = false },
            title = { Text(stringResource(R.string.shell_delete_all)) },
            text = { Text(stringResource(R.string.shell_delete_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        erase = false
                        model.clearAll()
                    },
                ) {
                    Text(stringResource(R.string.shell_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { erase = false }) {
                    Text(stringResource(R.string.shell_cancel))
                }
            },
        )
    if (restore)
        AlertDialog(
            onDismissRequest = { restore = false },
            title = { Text(stringResource(R.string.shell_restore)) },
            text = { Text(stringResource(R.string.shell_restore_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restore = false
                        open.launch(
                            arrayOf("application/json", "text/plain", "application/octet-stream"),
                        )
                    },
                ) {
                    Text(stringResource(R.string.shell_choose_file))
                }
            },
            dismissButton = {
                TextButton(onClick = { restore = false }) {
                    Text(stringResource(R.string.shell_cancel))
                }
            },
        )
    if (licenses) {
        var text by remember { mutableStateOf("") }
        LaunchedEffect(Unit) {
            text =
                withContext(Dispatchers.IO) {
                    listOf("ibm_plex_arabic_ofl.txt", "aref_ruqaa_ofl.txt", "reem_kufi_ofl.txt")
                        .joinToString("\n\n") {
                            context.assets.open("licenses/$it").bufferedReader().use { reader ->
                                reader.readText()
                            }
                        }
                }
        }
        AlertDialog(
            onDismissRequest = { licenses = false },
            title = { Text(stringResource(R.string.shell_licenses)) },
            text = {
                Text(
                    text,
                    Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { licenses = false }) {
                    Text(stringResource(R.string.shell_close))
                }
            },
        )
    }
}

@Composable
private fun SettingGroup(title: Int, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SettingSwitch(label: Int, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(value, onChange)
    }
}
