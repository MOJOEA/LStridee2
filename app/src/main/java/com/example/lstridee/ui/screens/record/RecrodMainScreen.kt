package com.example.lstridee.ui.screens.record

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.lstridee.AppRouter
import com.example.lstridee.data.local.SecureTokenManager
import com.example.lstridee.ui.components.bottomBar.AppBottomBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private const val RECORD_API_BASE_URL = "http://10.0.2.2:3000"
private const val RECORD_HEADER_IMAGE = "/uploads/exercises/3_4_Sit-Up/0.jpg"
private val RecordPurple = Color(0xFFD9C7F2)
private val RecordSelectedSurface = Color(0xFFF1EAF8)

private enum class RecordPlanTab(val title: String) {
    Mine("My Plan"), Saved("Saved Plans")
}

private data class RecordPlan(
    val id: String,
    val name: String,
    val exerciseCount: Int,
    val description: String?,
    val creatorName: String?,
    val visibility: String
)

private data class RecordPlanExercise(
    val id: String,
    val exerciseId: String,
    val name: String,
    val sets: Int,
    val reps: Int,
    val weight: Double,
    val level: String,
    val imagePath: String?
)

private data class RecordExerciseInfo(
    val name: String,
    val equipment: String,
    val level: String,
    val category: String,
    val muscles: String,
    val instructions: List<String>,
    val imagePath: String?
)

private data class SessionSet(val reps: Int, val weight: Double, val completed: Boolean = false)
private data class SessionExercise(
    val id: String,
    val exerciseId: String,
    val name: String,
    val equipment: String,
    val description: String,
    val level: String,
    val imagePath: String?,
    val sets: List<SessionSet>
)
private data class WorkoutSession(
    val planId: String,
    val planName: String,
    val exercises: List<SessionExercise>,
    val startedAtMillis: Long,
    val pausedDurationMillis: Long = 0L,
    val paused: Boolean = false
)
private data class WorkoutSummary(
    val sets: Int,
    val exercises: Int,
    val totalWeight: Double,
    val durationMillis: Long,
    val appName: String,
    val email: String
)
private data class AvailableExercise(val id: String, val name: String, val level: String, val imagePath: String?)

@Composable
fun RecordMainScreen() {
    val context = LocalContext.current
    val tokenManager = remember(context) { SecureTokenManager(context) }
    val navBackStackEntry = AppRouter.navController?.currentBackStackEntryAsState()?.value
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var plans by remember { mutableStateOf(emptyList<RecordPlan>()) }
    var selectedTab by remember { mutableStateOf(RecordPlanTab.Mine) }
    var selectedPlanId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var detailPlan by remember { mutableStateOf<RecordPlan?>(null) }
    var detailExercises by remember { mutableStateOf(emptyList<RecordPlanExercise>()) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf<String?>(null) }
    var selectedExercise by remember { mutableStateOf<RecordPlanExercise?>(null) }
    var exerciseInfo by remember { mutableStateOf<RecordExerciseInfo?>(null) }
    var exerciseInfoLoading by remember { mutableStateOf(false) }
    var exerciseInfoError by remember { mutableStateOf<String?>(null) }
    var workoutSession by remember { mutableStateOf<WorkoutSession?>(null) }
    var workoutSummary by remember { mutableStateOf<WorkoutSummary?>(null) }
    var timerTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmLeaveSession by remember { mutableStateOf(false) }
    var addExerciseDialog by remember { mutableStateOf(false) }
    var exerciseSearch by remember { mutableStateOf("") }
    var exerciseCategory by remember { mutableStateOf<String?>(null) }
    var exerciseCategories by remember { mutableStateOf(emptyList<String>()) }
    var availableExercises by remember { mutableStateOf(emptyList<AvailableExercise>()) }
    var exerciseSearchLoading by remember { mutableStateOf(false) }
    var exerciseSearchError by remember { mutableStateOf<String?>(null) }
    var exerciseSearchRetry by remember { mutableIntStateOf(0) }
    var startingWorkout by remember { mutableStateOf(false) }

    BackHandler(enabled = workoutSession != null) { confirmLeaveSession = true }
    BackHandler(enabled = workoutSummary != null) { workoutSummary = null; selectedPlanId = null }

    LaunchedEffect(workoutSession?.paused, workoutSession?.startedAtMillis) {
        while (workoutSession != null) {
            delay(1000)
            timerTick = System.currentTimeMillis()
        }
    }
    LaunchedEffect(addExerciseDialog, exerciseSearch, exerciseCategory, exerciseSearchRetry) {
        if (!addExerciseDialog) return@LaunchedEffect
        exerciseSearchLoading = true
        exerciseSearchError = null
        try {
            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to add exercises.")
            if (exerciseCategories.isEmpty()) {
                exerciseCategories = withContext(Dispatchers.IO) { loadExerciseCategories(token) }
            }
            availableExercises = withContext(Dispatchers.IO) { searchRecordExercises(token, exerciseSearch.trim(), exerciseCategory) }
        } catch (e: Exception) {
            exerciseSearchError = e.message ?: "Could not load exercises."
        } finally {
            exerciseSearchLoading = false
        }
    }

    fun openPlanDetails(plan: RecordPlan) {
        detailPlan = plan
        detailExercises = emptyList()
        detailError = null
        scope.launch {
            detailLoading = true
            try {
                val token = tokenManager.getAccessToken()
                    ?: throw IllegalStateException("Please log in to view plan details.")
                detailExercises = withContext(Dispatchers.IO) { loadRecordPlanDetails(plan.id, token) }
            } catch (e: Exception) {
                detailError = e.message ?: "Could not load plan details."
            } finally {
                detailLoading = false
            }
        }
    }

    LaunchedEffect(retry, selectedTab) {
        loading = true
        error = null
        try {
            val token = tokenManager.getAccessToken()
                ?: throw IllegalStateException("Please log in to choose a workout plan.")
            plans = withContext(Dispatchers.IO) { loadRecordPlans(token, selectedTab) }
        } catch (e: Exception) {
            error = e.message ?: "Could not load workout plans."
        } finally {
            loading = false
        }
    }

    Scaffold(
        bottomBar = {
            val session = workoutSession
            if (workoutSummary != null) Unit
            else if (session == null) AppBottomBar(currentDestination = currentDestination)
            else WorkoutSessionControls(
                paused = session.paused,
                saving = startingWorkout,
                onStopResume = {
                    val now = System.currentTimeMillis()
                    workoutSession = if (session.paused) session.copy(startedAtMillis = now, paused = false)
                    else session.copy(
                        pausedDurationMillis = sessionElapsedMillis(session, now),
                        startedAtMillis = 0L,
                        paused = true
                    )
                },
                onSave = {
                    val summary = createWorkoutSummary(
                        session,
                        System.currentTimeMillis(),
                        context.getString(com.example.lstridee.R.string.app_name),
                        tokenManager.getUser()?.email.orEmpty()
                    )
                    scope.launch {
                        startingWorkout = true
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to save workout history.")
                            withContext(Dispatchers.IO) { saveWorkoutHistory(session, token) }
                            workoutSession = null
                            workoutSummary = summary
                            confirmLeaveSession = false
                        } catch (e: Exception) {
                            snackbarHostState.showSnackbar(e.message ?: "Could not save workout history.")
                        } finally {
                            startingWorkout = false
                        }
                    }
                },
                onExit = { confirmLeaveSession = true }
            )
        },
        floatingActionButton = {
            val selected = plans.firstOrNull { it.id == selectedPlanId }
            if (workoutSession == null && workoutSummary == null && detailPlan == null && selected != null) {
                ExtendedFloatingActionButton(
                    onClick = {
                        scope.launch {
                            startingWorkout = true
                            try {
                                val token = tokenManager.getAccessToken()
                                    ?: throw IllegalStateException("Please log in to start a workout.")
                                val exercises = withContext(Dispatchers.IO) {
                                    loadRecordPlanDetails(selected.id, token).map { item ->
                                        val info = runCatching { loadRecordExerciseInfo(item.exerciseId, token) }.getOrNull()
                                        SessionExercise(
                                            id = "${item.exerciseId}_${System.nanoTime()}",
                                            exerciseId = item.exerciseId,
                                            name = info?.name?.ifBlank { item.name } ?: item.name,
                                            equipment = info?.equipment.orEmpty(),
                                            description = info?.instructions?.joinToString(" ").orEmpty(),
                                            level = info?.level?.ifBlank { item.level } ?: item.level,
                                            imagePath = info?.imagePath ?: item.imagePath,
                                            sets = List(item.sets.coerceAtLeast(1)) { SessionSet(item.reps, item.weight) }
                                        )
                                    }
                                }
                                workoutSession = WorkoutSession(
                                    planId = selected.id,
                                    planName = selected.name,
                                    exercises = exercises,
                                    startedAtMillis = System.currentTimeMillis()
                                )
                                detailPlan = null
                            } catch (e: Exception) {
                                snackbarHostState.showSnackbar(e.message ?: "Could not start workout.")
                            } finally {
                                startingWorkout = false
                            }
                        }
                    },
                    containerColor = RecordPurple,
                    contentColor = Color.Black,
                    icon = { Icon(Icons.Default.Check, contentDescription = null) },
                    text = { Text("Start Workout", fontWeight = FontWeight.SemiBold) },
                    shape = RoundedCornerShape(28.dp)
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (workoutSummary != null) {
            WorkoutSummaryPage(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                summary = workoutSummary!!,
                onFinish = { workoutSummary = null; selectedPlanId = null }
            )
        } else if (workoutSession != null) {
            WorkoutSessionPage(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                session = workoutSession!!,
                elapsedMillis = sessionElapsedMillis(workoutSession!!, timerTick),
                onAddSet = { exerciseId -> workoutSession = updateSessionExercise(workoutSession!!) { exercise ->
                    if (exercise.id == exerciseId) exercise.copy(sets = exercise.sets + SessionSet(exercise.sets.lastOrNull()?.reps ?: 0, exercise.sets.lastOrNull()?.weight ?: 0.0)) else exercise
                } },
                onRemoveExercise = { exerciseId -> workoutSession = workoutSession!!.copy(exercises = workoutSession!!.exercises.filterNot { it.id == exerciseId }) },
                onUpdateSet = { exerciseId, setIndex, updated -> workoutSession = updateSessionExercise(workoutSession!!) { exercise ->
                    if (exercise.id == exerciseId) exercise.copy(sets = exercise.sets.mapIndexed { index, set -> if (index == setIndex) updated else set }) else exercise
                } },
                onAddExercise = {
                    addExerciseDialog = true
                    exerciseSearch = ""
                    exerciseCategory = null
                },
                onExerciseInfo = { exercise ->
                    val data = RecordPlanExercise("", exercise.exerciseId, exercise.name, exercise.sets.size, exercise.sets.firstOrNull()?.reps ?: 0, exercise.sets.firstOrNull()?.weight ?: 0.0, exercise.level, exercise.imagePath)
                    selectedExercise = data
                    exerciseInfo = null
                    exerciseInfoError = null
                    scope.launch {
                        exerciseInfoLoading = true
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to view exercise details.")
                            exerciseInfo = withContext(Dispatchers.IO) { loadRecordExerciseInfo(exercise.exerciseId, token) }
                        } catch (e: Exception) {
                            exerciseInfoError = e.message ?: "Could not load exercise details."
                        } finally {
                            exerciseInfoLoading = false
                        }
                    }
                }
            )
        } else if (detailPlan == null) {
            Column(Modifier.fillMaxSize().padding(innerPadding)) {
                RecordHeroHeader()
                Row(
                    Modifier.fillMaxWidth()
                        .height(48.dp)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(0.5.dp, Color.LightGray)
                ) {
                    RecordPlanTab.entries.forEach { tab ->
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .background(if (selectedTab == tab) RecordPurple else MaterialTheme.colorScheme.surface)
                                .clickable { if (selectedTab != tab) { selectedTab = tab; selectedPlanId = null } },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(tab.title, fontSize = 13.sp, fontWeight = if (selectedTab == tab) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
                when {
                    loading -> Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = RecordPurple) }
                    error != null -> Box(Modifier.fillMaxSize().weight(1f).padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { retry++ }) { Text("Try again") }
                        }
                    }
                    plans.isEmpty() -> Box(Modifier.fillMaxSize().weight(1f).padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("No workout plans available.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(plans, key = { it.id }) { plan ->
                            val selected = plan.id == selectedPlanId
                            RecordPlanCard(
                                plan = plan,
                                selected = selected,
                                token = tokenManager.getAccessToken().orEmpty(),
                                onSelect = { selectedPlanId = if (selected) null else plan.id },
                                onOpenDetails = { openPlanDetails(plan) }
                            )
                        }
                    }
                }
            }
        } else {
            RecordPlanDetailPage(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                plan = detailPlan!!,
                exercises = detailExercises,
                loading = detailLoading,
                error = detailError,
                onBack = { detailPlan = null },
                onRetry = { openPlanDetails(detailPlan!!) },
                onExerciseInfo = { item ->
                    selectedExercise = item
                    exerciseInfo = null
                    exerciseInfoError = null
                    scope.launch {
                        exerciseInfoLoading = true
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to view exercise details.")
                            exerciseInfo = withContext(Dispatchers.IO) { loadRecordExerciseInfo(item.exerciseId, token) }
                        } catch (e: Exception) {
                            exerciseInfoError = e.message ?: "Could not load exercise details."
                        } finally {
                            exerciseInfoLoading = false
                        }
                    }
                }
            )
        }
    }

    selectedExercise?.let { exercise ->
        RecordExerciseInfoDialog(exercise, exerciseInfo, exerciseInfoLoading, exerciseInfoError) { selectedExercise = null }
    }
    if (addExerciseDialog && workoutSession != null) {
        AddSessionExerciseDialog(
            search = exerciseSearch,
            onSearchChange = { exerciseSearch = it },
            categories = exerciseCategories,
            selectedCategory = exerciseCategory,
            onCategoryChange = { exerciseCategory = it },
            exercises = availableExercises,
            loading = exerciseSearchLoading,
            error = exerciseSearchError,
            onRetry = { exerciseSearchRetry++ },
            onDismiss = { addExerciseDialog = false },
                onAdd = { exercise ->
                    scope.launch {
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to add exercises.")
                            val info = withContext(Dispatchers.IO) { loadRecordExerciseInfo(exercise.id, token) }
                            val session = workoutSession ?: return@launch
                            workoutSession = session.copy(exercises = session.exercises + SessionExercise(
                                id = "${exercise.id}_${System.nanoTime()}",
                                exerciseId = exercise.id,
                                name = info.name.ifBlank { exercise.name },
                                equipment = info.equipment,
                                description = info.instructions.joinToString(" "),
                                level = info.level.ifBlank { exercise.level },
                                imagePath = info.imagePath ?: exercise.imagePath,
                                sets = listOf(SessionSet(0, 0.0))
                            ))
                            addExerciseDialog = false
                        } catch (e: Exception) {
                            exerciseSearchError = e.message ?: "Could not add this exercise."
                        }
                    }
            }
        )
    }
    if (confirmLeaveSession) {
        AlertDialog(
            onDismissRequest = { confirmLeaveSession = false },
            title = { Text("Leave workout?") },
            text = { Text("Your workout will stop and its history will not be saved.") },
            confirmButton = {
                TextButton(onClick = {
                    workoutSession = null
                    selectedPlanId = null
                    confirmLeaveSession = false
                }) { Text("Leave without saving") }
            },
            dismissButton = { TextButton(onClick = { confirmLeaveSession = false }) { Text("Keep working out") } }
        )
    }
}

@Composable
private fun RecordHeroHeader() {
    Box(Modifier.fillMaxWidth().height(224.dp)) {
        RecordImage(RECORD_HEADER_IMAGE, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 18.dp)) {
            Text("RECORD", fontSize = 12.sp, color = Color.White.copy(alpha = 0.86f), fontWeight = FontWeight.Bold)
            Text("Choose your workout", fontSize = 25.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RecordPlanDetailPage(
    modifier: Modifier,
    plan: RecordPlan,
    exercises: List<RecordPlanExercise>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onExerciseInfo: (RecordPlanExercise) -> Unit
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text(plan.name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(plan.creatorName ?: "Workout plan", fontSize = 12.sp)
            }
        }
        if (!plan.description.isNullOrBlank()) {
            Card(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = RecordSelectedSurface)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("ABOUT THIS PLAN", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(plan.description, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }
        when {
            loading -> Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = RecordPurple) }
            error != null -> Box(Modifier.fillMaxSize().weight(1f).padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text("Tap to try again") }
                }
            }
            exercises.isEmpty() -> Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) { Text("No exercises in this plan yet.") }
            else -> LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(exercises, key = { it.id }) { exercise ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (exercise.imagePath != null) RecordImage(exercise.imagePath, Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)))
                            else Surface(Modifier.size(58.dp), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.FitnessCenter, contentDescription = null) }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(exercise.name, fontWeight = FontWeight.Medium, maxLines = 2)
                                Text("${exercise.sets} sets · ${exercise.reps} reps · ${exercise.weight} kg", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onExerciseInfo(exercise) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.Info, contentDescription = "Exercise information", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordExerciseInfoDialog(
    exercise: RecordPlanExercise,
    details: RecordExerciseInfo?,
    loading: Boolean,
    error: String?,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(Modifier.fillMaxWidth(0.92f).heightIn(max = 680.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(details?.name ?: exercise.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    IconButton(onClick = onDismiss) { Text("X", fontWeight = FontWeight.Bold) }
                }
                RecordImage(details?.imagePath ?: exercise.imagePath.orEmpty(), Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)))
                when {
                    loading -> Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = RecordPurple) }
                    error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                    details != null -> {
                        Text("Equipment: " + details.equipment.ifBlank { "Not specified" })
                        Text("Difficulty: " + details.level.ifBlank { "Not specified" })
                        Text("Exercise type: " + details.category.ifBlank { "Not specified" })
                        Text("Muscles: " + details.muscles.ifBlank { "Not specified" })
                        if (details.instructions.isNotEmpty()) {
                            Text("Instructions", fontWeight = FontWeight.SemiBold)
                            Text(details.instructions.mapIndexed { i, instruction -> "${i + 1}. $instruction" }.joinToString("\n"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutSessionControls(
    paused: Boolean,
    saving: Boolean,
    onStopResume: () -> Unit,
    onSave: () -> Unit,
    onExit: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF292929)).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(onClick = onStopResume, modifier = Modifier.weight(1f), enabled = !saving, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
            Icon(if (paused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text(if (paused) "Resume" else "Stop")
        }
        Button(onClick = onSave, modifier = Modifier.weight(1f), enabled = !saving, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2458))) {
            Text(if (saving) "Saving…" else "Save", color = Color.White)
        }
        OutlinedButton(onClick = onExit, modifier = Modifier.weight(1f), enabled = !saving, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
            Icon(Icons.Default.Close, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("Exit")
        }
    }
}

@Composable
private fun WorkoutSummaryPage(modifier: Modifier, summary: WorkoutSummary, onFinish: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val image = remember(summary) { renderWorkoutSummary(summary) }
    val download = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { image.compress(Bitmap.CompressFormat.PNG, 100, it) } == true
                    }.getOrDefault(false)
                }
                Toast.makeText(context, if (saved) "Image downloaded" else "Could not download image", Toast.LENGTH_SHORT).show()
            }
        }
    }
    Column(modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Good job!", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Workout completed", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Image(
                image.asImageBitmap(),
                contentDescription = "Workout summary image",
                modifier = Modifier.fillMaxWidth().aspectRatio(1080f / 1050f).clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Fit
            )
            OutlinedButton(onClick = { download.launch("LStridee-workout-${System.currentTimeMillis()}.png") }) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Download image")
            }
        }
        Button(onClick = onFinish, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2458))) {
            Text("Finish", color = Color.White)
        }
    }
}

private fun createWorkoutSummary(session: WorkoutSession, now: Long, appName: String, email: String): WorkoutSummary {
    val completed = session.exercises.map { exercise ->
        exercise to exercise.sets.filter { it.completed && it.reps > 0 }
    }.filter { it.second.isNotEmpty() }
    return WorkoutSummary(
        sets = completed.sumOf { it.second.size },
        exercises = completed.map { it.first.exerciseId }.distinct().size,
        totalWeight = completed.flatMap { it.second }.sumOf { it.weight.coerceAtLeast(0.0) * it.reps },
        durationMillis = sessionElapsedMillis(session, now),
        appName = appName,
        email = email
    )
}

private fun renderWorkoutSummary(summary: WorkoutSummary): Bitmap {
    val bitmap = Bitmap.createBitmap(1080, 1050, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(android.graphics.Color.rgb(246, 241, 250))
    paint.color = android.graphics.Color.WHITE
    canvas.drawRoundRect(24f, 24f, 1056f, 1026f, 64f, 64f, paint)
    paint.color = android.graphics.Color.rgb(232, 220, 248)
    canvas.drawRoundRect(64f, 68f, 1016f, 770f, 46f, 46f, paint)

    fun label(value: String, x: Float, y: Float, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.CENTER, maxWidth: Float = 900f) {
        paint.color = android.graphics.Color.rgb(40, 34, 48)
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.textAlign = align
        paint.textSize = size
        while (paint.measureText(value) > maxWidth && paint.textSize > 16f) paint.textSize -= 2f
        canvas.drawText(value, x, y, paint)
    }
    label("Workout summary", 540f, 155f, 44f, true)
    label("Time", 540f, 260f, 34f)
    label(formatWorkoutTime(summary.durationMillis), 540f, 410f, 110f, true)
    val weight = if (summary.totalWeight % 1.0 == 0.0) summary.totalWeight.toInt().toString() else summary.totalWeight.toString()
    listOf(
        Triple(220f, "Sets", summary.sets.toString()),
        Triple(540f, "Exercises", summary.exercises.toString()),
        Triple(860f, "Total weight", "$weight kg")
    ).forEach { (x, title, value) ->
        label(title, x, 565f, 30f, maxWidth = 280f)
        label(value, x, 635f, 46f, true, maxWidth = 280f)
    }
    label(summary.appName, 76f, 925f, 56f, true, Paint.Align.LEFT, 300f)
    label(summary.email, 1004f, 925f, 32f, align = Paint.Align.RIGHT, maxWidth = 610f)
    return bitmap
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkoutSessionPage(
    modifier: Modifier,
    session: WorkoutSession,
    elapsedMillis: Long,
    onAddSet: (String) -> Unit,
    onRemoveExercise: (String) -> Unit,
    onUpdateSet: (String, Int, SessionSet) -> Unit,
    onAddExercise: () -> Unit,
    onExerciseInfo: (SessionExercise) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { session.exercises.size.coerceAtLeast(1) })
    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxWidth().background(Color(0xFF292929)).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(session.planName, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("Time", color = Color.LightGray, fontSize = 12.sp)
            Text(formatWorkoutTime(elapsedMillis), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Medium)
        }
        if (session.exercises.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No exercises. Add an exercise to continue.")
            }
        } else {
            Text(
                "${pagerState.currentPage + 1} / ${session.exercises.size}  ·  Swipe left or right to change exercise",
                Modifier.fillMaxWidth().padding(top = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                pageSpacing = 10.dp
            ) { page ->
                session.exercises.getOrNull(page)?.let { exercise ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        SessionExerciseCard(exercise, onAddSet, onRemoveExercise, onUpdateSet, onExerciseInfo)
                    }
                }
            }
        }
        OutlinedButton(onClick = onAddExercise, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Add exercise")
        }
    }
}

@Composable
private fun SessionExerciseCard(
    exercise: SessionExercise,
    onAddSet: (String) -> Unit,
    onRemoveExercise: (String) -> Unit,
    onUpdateSet: (String, Int, SessionSet) -> Unit,
    onExerciseInfo: (SessionExercise) -> Unit
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth()) {
                if (!exercise.imagePath.isNullOrBlank()) {
                    RecordImage(exercise.imagePath, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp)))
                } else {
                    Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(42.dp))
                    }
                }
                Row(Modifier.align(Alignment.TopEnd).padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { onRemoveExercise(exercise.id) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Remove exercise", tint = Color.White)
                    }
                    IconButton(onClick = { onExerciseInfo(exercise) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Info, contentDescription = "Exercise information", tint = Color.White)
                    }
                }
            }
            Text(exercise.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Equipment: ${exercise.equipment.ifBlank { "Not specified" }}", Modifier.weight(1f), fontSize = 12.sp)
                if (exercise.level.isNotBlank()) AssistChip(onClick = {}, label = { Text(exercise.level) })
            }
            if (exercise.description.isNotBlank()) {
                Text(exercise.description, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 4)
            }
            Text("${exercise.sets.size} sets", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            exercise.sets.forEachIndexed { index, set ->
                Row(
                    Modifier.fillMaxWidth().background(if (set.completed) Color(0xFFD6F3D2) else Color(0xFFECECEC), RoundedCornerShape(8.dp)).padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Checkbox(checked = set.completed, onCheckedChange = { onUpdateSet(exercise.id, index, set.copy(completed = it)) }, modifier = Modifier.size(30.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("SETS", fontSize = 9.sp, maxLines = 1)
                        Text("${index + 1}", fontSize = 10.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("REPS", fontSize = 9.sp, maxLines = 1)
                        CompactSetValueField(set.reps.toString(), KeyboardType.Number, Modifier.width(42.dp)) { input ->
                            onUpdateSet(exercise.id, index, set.copy(reps = input.toIntOrNull() ?: 0))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("weight", fontSize = 9.sp, maxLines = 1)
                        CompactSetValueField(
                            if (set.weight % 1.0 == 0.0) set.weight.toInt().toString() else set.weight.toString(),
                            KeyboardType.Decimal,
                            Modifier.width(46.dp)
                        ) { input -> onUpdateSet(exercise.id, index, set.copy(weight = input.toDoubleOrNull() ?: 0.0)) }
                    }
                }
            }
            TextButton(onClick = { onAddSet(exercise.id) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("Add set")
            }
        }
    }
}

@Composable
private fun CompactSetValueField(
    value: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.widthIn(min = 42.dp, max = 46.dp).height(28.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFF999999), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = Color.Black)
    )
}

@Composable
private fun AddSessionExerciseDialog(
    search: String,
    onSearchChange: (String) -> Unit,
    categories: List<String>,
    selectedCategory: String?,
    onCategoryChange: (String?) -> Unit,
    exercises: List<AvailableExercise>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onAdd: (AvailableExercise) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.88f), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Add exercise", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
                }
                OutlinedTextField(search, onSearchChange, modifier = Modifier.fillMaxWidth(), label = { Text("Search exercise name") }, singleLine = true)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selectedCategory == null, onClick = { onCategoryChange(null) }, label = { Text("All") })
                    categories.forEach { category ->
                        FilterChip(selectedCategory == category, onClick = { onCategoryChange(category) }, label = { Text(category) })
                    }
                }
                when {
                    loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = RecordPurple) }
                    error != null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = onRetry) { Text("Try again") }
                        }
                    }
                    exercises.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("No exercises found.") }
                    else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(exercises, key = { it.id }) { exercise ->
                            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!exercise.imagePath.isNullOrBlank()) RecordImage(exercise.imagePath, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
                                Column(Modifier.weight(1f)) {
                                    Text(exercise.name, fontWeight = FontWeight.Medium, maxLines = 2)
                                    Text(exercise.level, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(onClick = { onAdd(exercise) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), colors = ButtonDefaults.buttonColors(containerColor = RecordPurple, contentColor = Color.Black)) { Text("Add") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordPlanCard(
    plan: RecordPlan,
    selected: Boolean,
    token: String,
    onSelect: () -> Unit,
    onOpenDetails: () -> Unit
) {
    var coverPath by remember(plan.id) { mutableStateOf<String?>(null) }
    var coverLoading by remember(plan.id) { mutableStateOf(true) }

    LaunchedEffect(plan.id, token) {
        coverLoading = true
        coverPath = withContext(Dispatchers.IO) {
            runCatching { loadRecordPlanCover(plan.id, token) }.getOrNull()
        }
        coverLoading = false
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenDetails),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) RecordSelectedSurface else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 82.dp).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (coverLoading && coverPath == null) {
                Surface(Modifier.size(58.dp), color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                    Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
                }
            } else if (coverPath != null) {
                RecordImage(coverPath!!, Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)))
            } else {
                Surface(Modifier.size(58.dp), color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.FitnessCenter, contentDescription = null) }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(plan.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text("${plan.exerciseCount} exercises", fontSize = 13.sp, color = Color.DarkGray)
                if (!plan.description.isNullOrBlank()) {
                    Text(plan.description, fontSize = 11.sp, maxLines = 1, color = Color.DarkGray)
                }
            }
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(10.dp),
                color = if (selected) RecordPurple else Color(0xFFF8F5FA),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB7B1BC))
            ) {
                IconButton(onClick = onSelect, modifier = Modifier.fillMaxSize()) {
                    if (selected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Selected plan",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordImage(path: String, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val url = if (path.startsWith("http")) path else RECORD_API_BASE_URL + "/" + path.trimStart('/')
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                try {
                    connection.inputStream.use { BitmapFactory.decodeStream(it) }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(bitmap!!.asImageBitmap(), contentDescription = "Workout plan image", modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

private fun loadRecordPlans(token: String, tab: RecordPlanTab): List<RecordPlan> {
    val endpoint = when (tab) {
        RecordPlanTab.Mine -> "/api/workout-templates?me=true&limit=20"
        RecordPlanTab.Saved -> "/api/savedtemplate?limit=20"
    }
    val response = recordApiRequest("GET", endpoint, token)
    val data = response.optJSONArray("data") ?: JSONArray()
    return List(data.length()) { index ->
        val item = data.getJSONObject(index)
        val creator = item.optJSONObject("creator")
        RecordPlan(
            id = item.optString("id"),
            name = item.optString("name", "Workout plan"),
            exerciseCount = item.optInt("exerciseCount"),
            description = item.optString("description").takeUnless { it.isBlank() || it == "null" },
            creatorName = creator?.optString("name")?.takeUnless { it.isNullOrBlank() || it == "null" },
            visibility = item.optString("visibility")
        )
    }
}

private fun loadRecordPlanCover(planId: String, token: String): String? {
    val data = recordApiRequest("GET", "/api/workout-templates/$planId", token).optJSONObject("data")
    val exercise = data?.optJSONArray("exercise")?.optJSONObject(0) ?: return null
    return exercise.optJSONArray("images")?.optString(0)?.takeUnless { it.isBlank() || it == "null" }
}

private fun loadRecordPlanDetails(planId: String, token: String): List<RecordPlanExercise> {
    val data = recordApiRequest("GET", "/api/workout-templates/$planId", token).optJSONObject("data")
        ?: return emptyList()
    val exercises = data.optJSONArray("exercise") ?: data.optJSONArray("exercises") ?: JSONArray()
    return List(exercises.length()) { index ->
        val exercise = exercises.optJSONObject(index) ?: JSONObject()
        val images = exercise.optJSONArray("images")
        RecordPlanExercise(
            id = exercise.optString("id", index.toString()),
            exerciseId = exercise.optString("exerciseId"),
            name = exercise.optString("name", "Exercise").takeUnless { it == "null" }.orEmpty(),
            sets = exercise.optInt("sets"),
            reps = exercise.optInt("reps"),
            weight = exercise.optDouble("weight", 0.0),
            level = exercise.optString("level").takeUnless { it == "null" }.orEmpty(),
            imagePath = images?.optString(0)?.takeUnless { it.isBlank() || it == "null" }
        )
    }
}

private fun loadRecordExerciseInfo(exerciseId: String, token: String): RecordExerciseInfo {
    val exercise = recordApiRequest("GET", "/api/exercises/$exerciseId", token).optJSONObject("data")
        ?: throw IllegalStateException("Exercise details were empty.")
    fun values(key: String): List<String> {
        val items = exercise.optJSONArray(key) ?: return emptyList()
        return List(items.length()) { items.optString(it) }.filter { it.isNotBlank() && it != "null" }
    }
    return RecordExerciseInfo(
        name = exercise.optString("name", "Exercise"),
        equipment = exercise.optString("equipment").takeUnless { it == "null" }.orEmpty(),
        level = exercise.optString("level").takeUnless { it == "null" }.orEmpty(),
        category = exercise.optString("category").takeUnless { it == "null" }.orEmpty(),
        muscles = (values("primaryMuscles") + values("secondaryMuscles")).distinct().joinToString(", "),
        instructions = values("instructions"),
        imagePath = values("images").firstOrNull()
    )
}

private fun loadExerciseCategories(token: String): List<String> {
    val data = recordApiRequest("GET", "/api/types", token).optJSONObject("data")
    val categories = data?.optJSONObject("exercise")?.optJSONArray("category") ?: JSONArray()
    return List(categories.length()) { categories.optString(it) }.filter { it.isNotBlank() }
}

private fun searchRecordExercises(
    token: String,
    name: String,
    category: String?
): List<AvailableExercise> {
    val params = mutableListOf("limit=100")
    if (name.isNotBlank()) params += "name=${URLEncoder.encode(name, StandardCharsets.UTF_8.name())}"
    if (!category.isNullOrBlank()) params += "category=${URLEncoder.encode(category, StandardCharsets.UTF_8.name())}"
    val response = recordApiRequest("GET", "/api/exercises?${params.joinToString("&")}", token)
    val data = response.optJSONArray("data") ?: JSONArray()
    val exercises = List(data.length()) { index ->
        val item = data.optJSONObject(index) ?: JSONObject()
        val images = item.optJSONArray("images")
        AvailableExercise(
            id = item.optString("id"),
            name = item.optString("name", "Exercise"),
            level = item.optString("level").takeUnless { it == "null" }.orEmpty(),
            imagePath = images?.optString(0)?.takeUnless { it.isBlank() || it == "null" }
        )
    }.filter { it.id.isNotBlank() }
    return exercises
}

private fun updateSessionExercise(session: WorkoutSession, transform: (SessionExercise) -> SessionExercise): WorkoutSession =
    session.copy(exercises = session.exercises.map(transform))

private fun sessionElapsedMillis(session: WorkoutSession, now: Long): Long =
    if (session.paused) session.pausedDurationMillis
    else session.pausedDurationMillis + (now - session.startedAtMillis).coerceAtLeast(0L)

private fun formatWorkoutTime(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}

private fun saveWorkoutHistory(session: WorkoutSession, token: String) {
    val activities = JSONArray()
    session.exercises.forEach { exercise ->
        exercise.sets.filter { it.completed && it.reps > 0 }.forEach { set ->
            activities.put(
                JSONObject()
                    .put("exerciseId", exercise.exerciseId)
                    .put("sets", 1)
                    .put("reps", set.reps)
                    .put("weight", set.weight.coerceAtLeast(0.0))
            )
        }
    }
    if (activities.length() == 0) throw IllegalStateException("Mark at least one completed set before saving.")
    val connection = URL("$RECORD_API_BASE_URL/api/activity-history").openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.doOutput = true
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.outputStream.use { it.write(activities.toString().toByteArray(StandardCharsets.UTF_8)) }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (status !in 200..299) {
            val message = runCatching { JSONObject(response).optString("message") }.getOrNull()
            throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "Could not save workout history (HTTP $status).")
        }
    } finally {
        connection.disconnect()
    }
}

private fun recordApiRequest(method: String, path: String, token: String): JSONObject {
    val connection = URL(RECORD_API_BASE_URL + path).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = method
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Accept", "application/json")
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (status !in 200..299) {
            val message = runCatching { JSONObject(text).optString("message") }.getOrNull()
            throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "Request failed (HTTP $status).")
        }
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    } finally {
        connection.disconnect()
    }
}
