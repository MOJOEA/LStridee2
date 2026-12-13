package com.example.lstridee.ui.screens.temp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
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

private const val API_BASE_URL = "http://10.0.2.2:3000"
private const val PLAN_HEADER_IMAGE_URL = "/uploads/exercises/3_4_Sit-Up/0.jpg"

private enum class PlanTab(val label: String, val query: String) {
    Mine("My Plan", "?me=true"),
    Public("Public", ""),
    Following("Following", "?following=true")
}

private data class PlanRow(
    val id: String,
    val name: String,
    val count: Int,
    val creator: String?,
    val creatorId: String?,
    val description: String?,
    val visibility: String
)

private data class ExerciseItem(
    val id: String,
    val name: String,
    val level: String,
    val category: String,
    val muscles: String,
    val imageUrl: String?
)

private data class PlanExerciseDetail(
    val id: String,
    val exerciseId: String,
    val sets: Int,
    val reps: Int,
    val weight: Double,
    val name: String,
    val imageUrl: String?
)

private data class ExerciseSettings(val sets: Int = 0, val reps: Int = 0, val weight: Double = 0.0)

private data class ExerciseApiDetails(
    val name: String,
    val force: String,
    val equipment: String,
    val level: String,
    val category: String,
    val primaryMuscles: String,
    val secondaryMuscles: String,
    val images: List<String>,
    val instructions: List<String>
)
private data class ExerciseFilterGroup(
    val title: String,
    val queryKey: String,
    val options: List<String>
)

private val exerciseFilterGroups = listOf(
    ExerciseFilterGroup("Equipment", "equipment", listOf(
        "medicine ball", "dumbbell", "body only", "bands", "kettlebells",
        "foam roll", "cable", "machine", "barbell", "exercise ball", "e-z curl bar", "other"
    )),
    ExerciseFilterGroup("Difficulty", "level", listOf("beginner", "intermediate", "expert")),
    ExerciseFilterGroup("Exercise type", "category", listOf(
        "powerlifting", "strength", "stretching", "cardio",
        "olympic weightlifting", "strongman", "plyometrics"
    )),
    ExerciseFilterGroup("Muscle", "muscle", listOf(
        "abdominals", "abductors", "adductors", "biceps", "calves", "chest",
        "forearms", "glutes", "hamstrings", "lats", "lower back", "middle back",
        "neck", "quadriceps", "shoulders", "traps", "triceps"
    ))
)
private fun emptyPlanMessage(tab: PlanTab): String = when (tab) {
    PlanTab.Mine -> "You haven't created any plans yet. Try creating your workout plan."
    PlanTab.Public -> "There are no public plans yet."
    PlanTab.Following -> "People you follow haven't created any plans yet."
}

@Composable
fun TempMainScreen() {
    val context = LocalContext.current
    val tokenManager = remember(context) { SecureTokenManager(context) }
    val navEntry = AppRouter.navController?.currentBackStackEntryAsState()?.value
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(PlanTab.Mine) }
    var plans by remember { mutableStateOf(emptyList<PlanRow>()) }
    var openedPlan by remember { mutableStateOf<PlanRow?>(null) }
    var planExercises by remember { mutableStateOf(emptyList<PlanExerciseDetail>()) }
    var planDetailLoading by remember { mutableStateOf(false) }
    var planDetailError by remember { mutableStateOf<String?>(null) }
    var planDetailRetry by remember { mutableIntStateOf(0) }
    var planLoading by remember { mutableStateOf(true) }
    var planError by remember { mutableStateOf<String?>(null) }
    var planRetry by remember { mutableIntStateOf(0) }

    var createPage by remember { mutableStateOf(false) }
    var planName by remember { mutableStateOf("My Workout Plan") }
    var planDescription by remember { mutableStateOf("") }
    var templateId by remember { mutableStateOf<String?>(null) }
    var searchText by remember { mutableStateOf("") }
    var exerciseFilters by remember { mutableStateOf(emptyMap<String, String>()) }
    var exercises by remember { mutableStateOf(emptyList<ExerciseItem>()) }
    var exerciseLoading by remember { mutableStateOf(false) }
    var exerciseError by remember { mutableStateOf<String?>(null) }
    var exerciseRetry by remember { mutableIntStateOf(0) }
    var addingExerciseId by remember { mutableStateOf<String?>(null) }
    var addedExerciseIds by remember { mutableStateOf(emptySet<String>()) }
    var draftSettings by remember { mutableStateOf(emptyMap<String, ExerciseSettings>()) }
    var addedDetails by remember { mutableStateOf(emptyMap<String, PlanExerciseDetail>()) }
    var updatingDetailId by remember { mutableStateOf<String?>(null) }
    var selectedExercise by remember { mutableStateOf<ExerciseItem?>(null) }
    var exerciseInfo by remember { mutableStateOf<ExerciseApiDetails?>(null) }
    var exerciseInfoLoading by remember { mutableStateOf(false) }
    var exerciseInfoError by remember { mutableStateOf<String?>(null) }
    var addError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tab, planRetry, createPage, openedPlan?.id) {
        if (createPage || openedPlan != null) return@LaunchedEffect
        planLoading = true
        planError = null
        try {
            val token = tokenManager.getAccessToken()
                ?: throw IllegalStateException("Please log in to view workout plans.")
            val userId = tokenManager.getUser()?.id.orEmpty()
            plans = withContext(Dispatchers.IO) { loadPlans(tab.query, token, userId) }
        } catch (e: Exception) {
            planError = e.message ?: "Could not load workout plans."
        } finally {
            planLoading = false
        }
    }

    LaunchedEffect(openedPlan?.id, planDetailRetry, createPage) {
        val plan = openedPlan ?: return@LaunchedEffect
        if (createPage) return@LaunchedEffect
        planDetailLoading = true
        planDetailError = null
        try {
            val token = tokenManager.getAccessToken()
                ?: throw IllegalStateException("Please log in to view this plan.")
            planExercises = withContext(Dispatchers.IO) { loadPlanExercises(plan.id, token) }
        } catch (e: Exception) {
            planDetailError = e.message ?: "Could not load this workout plan."
        } finally {
            planDetailLoading = false
        }
    }
    LaunchedEffect(createPage, searchText, exerciseFilters, exerciseRetry) {
        if (!createPage) return@LaunchedEffect
        delay(300)
        exerciseLoading = true
        exerciseError = null
        try {
            val token = tokenManager.getAccessToken()
                ?: throw IllegalStateException("Please log in to search exercises.")
            exercises = withContext(Dispatchers.IO) {
                searchExercises(searchText.trim(), exerciseFilters, token)
            }
        } catch (e: Exception) {
            exerciseError = e.message ?: "Could not load exercises."
        } finally {
            exerciseLoading = false
        }
    }

    Scaffold(
        bottomBar = {
            if (createPage) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                try {
                                    val id = templateId
                                    if (id != null && openedPlan == null) {
                                        val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to save this plan.")
                                        withContext(Dispatchers.IO) {
                                            updateWorkoutPlan(
                                                PlanRow(id, planName.trim(), addedExerciseIds.size, null, null, planDescription.trim(), "PUBLIC"),
                                                token
                                            )
                                        }
                                    }
                                    createPage = false
                                    tab = PlanTab.Mine
                                    planRetry++
                                    templateId = null
                                    searchText = ""
                                    exerciseFilters = emptyMap()
                                    addedExerciseIds = emptySet()
                                    addedDetails = emptyMap()
                                    draftSettings = emptyMap()
                                    addError = null
                                    if (openedPlan != null) planDetailRetry++
                                    else { planName = "My Workout Plan"; planDescription = "" }
                                } catch (e: Exception) {
                                    addError = e.message ?: "Could not save workout plan details."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9C7F2))
                    ) {
                        Text("Finish", color = Color.Black)
                    }
                }
            } else {
                AppBottomBar(navEntry?.destination)
            }
        },
        floatingActionButton = {
            if (!createPage && openedPlan == null) {
                ExtendedFloatingActionButton(
                    onClick = {
                        planName = "My Workout Plan"
                        planDescription = ""
                        templateId = null
                        searchText = ""
                        exerciseFilters = emptyMap()
                        addedExerciseIds = emptySet()
                            addedDetails = emptyMap()
                            draftSettings = emptyMap()
                        addError = null
                        createPage = true
                    },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Create workout") }
                )
            }
        }
    ) { padding ->
        if (createPage) {
            WorkoutPlanCreatePage(
                modifier = Modifier.fillMaxSize().padding(padding),
                planName = planName,
                onPlanNameChange = { planName = it },
                planDescription = planDescription,
                onPlanDescriptionChange = { planDescription = it },
                addingToExistingPlan = templateId != null,
                searchText = searchText,
                onSearchChange = { searchText = it },
                filters = exerciseFilters,
                onFilterChange = { key, value ->
                    exerciseFilters = if (value == null) exerciseFilters - key else exerciseFilters + (key to value)
                },
                exercises = exercises,
                loading = exerciseLoading,
                error = exerciseError,
                addError = addError,
                retry = { exerciseRetry++ },
                addingExerciseId = addingExerciseId,
                addedExerciseIds = addedExerciseIds,
                addedDetails = addedDetails,
                draftSettings = draftSettings,
                onDraftChange = { id, value -> draftSettings = draftSettings + (id to value) },
                updatingDetailId = updatingDetailId,
                onUpdateDetail = { updated ->
                    val previous = addedDetails[updated.exerciseId]
                    addedDetails = addedDetails + (updated.exerciseId to updated)
                    scope.launch {
                        updatingDetailId = updated.exerciseId
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to update exercise details.")
                            withContext(Dispatchers.IO) { saveExerciseDetail(updated, token) }
                        } catch (e: Exception) {
                            addError = e.message ?: "Could not save exercise settings."
                            if (previous != null) addedDetails = addedDetails + (updated.exerciseId to previous)
                        } finally {
                            updatingDetailId = null
                        }
                    }
                },
                onBack = { createPage = false },
                onAddExercise = { exercise ->
                    if (addingExerciseId == null && exercise.id !in addedExerciseIds) {
                        scope.launch {
                            addError = null
                            addingExerciseId = exercise.id
                            try {
                                val token = tokenManager.getAccessToken()
                                    ?: throw IllegalStateException("Please log in to add exercises.")
                                val planId = templateId ?: withContext(Dispatchers.IO) {
                                    createWorkoutPlan(token, planName.trim(), planDescription.trim())
                                }.also { templateId = it }
                                val addedDetail = withContext(Dispatchers.IO) {
                                    addExerciseToPlan(planId, exercise, draftSettings[exercise.id] ?: ExerciseSettings(), token)
                                }
                                addedDetails = addedDetails + (exercise.id to addedDetail)
                                addedExerciseIds = addedExerciseIds + exercise.id
                            } catch (e: Exception) {
                                addError = e.message ?: "Could not add this exercise."
                            } finally {
                                addingExerciseId = null
                            }
                        }
                    }
                }
            )
        } else if (openedPlan != null) {
            PlanDetailPage(
                modifier = Modifier.fillMaxSize().padding(padding),
                plan = openedPlan!!,
                exercises = planExercises,
                loading = planDetailLoading,
                error = planDetailError,
                canEdit = openedPlan?.creatorId == tokenManager.getUser()?.id,
                onBack = { openedPlan = null },
                onRetry = { planDetailRetry++ },
                onAddExercises = {
                    templateId = openedPlan!!.id
                    planName = openedPlan!!.name
                    planDescription = openedPlan!!.description.orEmpty()
                    addedDetails = planExercises.associateBy { it.exerciseId }
                    addedExerciseIds = planExercises.map { it.exerciseId }.toSet()
                    draftSettings = emptyMap()
                    searchText = ""
                    exerciseFilters = emptyMap()
                    addError = null
                    createPage = true
                },
                onUpdateExercise = { updated ->
                    scope.launch {
                        val previous = planExercises.firstOrNull { it.id == updated.id }
                        planExercises = planExercises.map { if (it.id == updated.id) updated else it }
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to edit exercises.")
                            withContext(Dispatchers.IO) { saveExerciseDetail(updated, token) }
                        } catch (e: Exception) {
                            if (previous != null) planExercises = planExercises.map { if (it.id == previous.id) previous else it }
                            planDetailError = e.message ?: "Could not update exercise settings."
                        }
                    }
                },
                onShowExerciseInfo = { item ->
                    selectedExercise = ExerciseItem(item.exerciseId, item.name, "", "", "", item.imageUrl)
                    exerciseInfo = null
                    exerciseInfoError = null
                    scope.launch {
                        exerciseInfoLoading = true
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to view exercise details.")
                            exerciseInfo = withContext(Dispatchers.IO) { loadExerciseDetails(item.exerciseId, token) }
                        } catch (e: Exception) {
                            exerciseInfoError = e.message ?: "Could not load exercise details."
                        } finally {
                            exerciseInfoLoading = false
                        }
                    }
                },
                onSavePlan = { updated ->
                    scope.launch {
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to edit this plan.")
                            withContext(Dispatchers.IO) { updateWorkoutPlan(updated, token) }
                            openedPlan = updated
                            planRetry++
                        } catch (e: Exception) {
                            planDetailError = e.message ?: "Could not update this plan."
                        }
                    }
                },
                onDeletePlan = {
                    scope.launch {
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to delete this plan.")
                            withContext(Dispatchers.IO) { deleteWorkoutPlan(openedPlan!!.id, token) }
                            openedPlan = null
                            planRetry++
                        } catch (e: Exception) {
                            planDetailError = e.message ?: "Could not delete this plan."
                        }
                    }
                },
                onDeleteExercise = { item ->
                    scope.launch {
                        try {
                            val token = tokenManager.getAccessToken() ?: throw IllegalStateException("Please log in to remove exercises.")
                            withContext(Dispatchers.IO) { deletePlanExercise(item.id, token) }
                            planDetailRetry++
                            planRetry++
                        } catch (e: Exception) {
                            planDetailError = e.message ?: "Could not remove this exercise."
                        }
                    }
                }
            )
        } else {
            PlanListPage(
                modifier = Modifier.fillMaxSize().padding(padding),
                token = tokenManager.getAccessToken().orEmpty(),
                tab = tab,
                onTabSelected = { tab = it },
                plans = plans,
                loading = planLoading,
                error = planError,
                retry = { planRetry++ },
                onPlanClick = { openedPlan = it }
            )
        }
    }
    selectedExercise?.let { exercise ->
        ExerciseInfoDialog(
            exercise = exercise,
            details = exerciseInfo,
            loading = exerciseInfoLoading,
            error = exerciseInfoError,
            onDismiss = { selectedExercise = null }
        )
    }
}

@Composable
private fun PlanListPage(
    modifier: Modifier,
    token: String,
    tab: PlanTab,
    onTabSelected: (PlanTab) -> Unit,
    plans: List<PlanRow>,
    loading: Boolean,
    error: String?,
    retry: () -> Unit,
    onPlanClick: (PlanRow) -> Unit
) {
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(224.dp)) {
            ExerciseThumbnail(PLAN_HEADER_IMAGE_URL, Modifier.fillMaxSize(), cornerRadius = 0.dp)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
            Column(
                Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("WORKOUT PLANS", color = Color.White.copy(alpha = 0.82f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("Find your next goal", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.White)) {
            PlanTab.entries.forEach { item ->
                Box(
                    Modifier.weight(1f).height(44.dp)
                        .background(if (tab == item) Color(0xFFD9C7F2) else Color.White)
                        .border(0.5.dp, Color.LightGray)
                        .clickable { onTabSelected(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.label, color = Color.Black, fontSize = 14.sp)
                }
            }
        }
        when {
            loading -> Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> Box(
                Modifier.fillMaxSize().weight(1f).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    Text("Tap to try again", Modifier.clickable(onClick = retry).padding(12.dp))
                }
            }
            plans.isEmpty() -> Box(
                Modifier.fillMaxSize().weight(1f).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(emptyPlanMessage(tab), fontSize = 18.sp)
            }
            else -> LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(plans, key = { it.id }) { plan ->
                    Card(Modifier.fillMaxWidth().clickable { onPlanClick(plan) }) {
                        Row(
                            Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PlanCoverThumbnail(plan.id, token)
                            Column(Modifier.weight(1f)) {
                                Text(plan.name, fontWeight = FontWeight.SemiBold)
                                Text(plan.count.toString() + " exercises", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                if (!plan.description.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(plan.description, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                }
                                if (!plan.creator.isNullOrBlank()) Text("by " + plan.creator, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanDetailPage(
    modifier: Modifier,
    plan: PlanRow,
    exercises: List<PlanExerciseDetail>,
    loading: Boolean,
    error: String?,
    canEdit: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onAddExercises: () -> Unit,
    onUpdateExercise: (PlanExerciseDetail) -> Unit,
    onShowExerciseInfo: (PlanExerciseDetail) -> Unit,
    onSavePlan: (PlanRow) -> Unit,
    onDeletePlan: () -> Unit,
    onDeleteExercise: (PlanExerciseDetail) -> Unit
) {
    var editing by remember(plan.id) { mutableStateOf(false) }
    var confirmingDelete by remember(plan.id) { mutableStateOf(false) }
    var selectedEditExercise by remember(plan.id) { mutableStateOf<PlanExerciseDetail?>(null) }
    var editSets by remember(plan.id) { mutableIntStateOf(0) }
    var editReps by remember(plan.id) { mutableIntStateOf(0) }
    var editWeight by remember(plan.id) { mutableStateOf(0.0) }
    var name by remember(plan.id) { mutableStateOf(plan.name) }
    var description by remember(plan.id) { mutableStateOf(plan.description.orEmpty()) }
    var visibility by remember(plan.id) { mutableStateOf(plan.visibility) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text(plan.name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(plan.creator ?: "Workout plan", fontSize = 12.sp)
            }
            if (canEdit) {
                TextButton(onClick = onAddExercises) { Text("Add exercises") }
                TextButton(onClick = { editing = true }) { Text("Edit") }
                TextButton(onClick = { confirmingDelete = true }) { Text("Delete") }
            }
        }
        if (!plan.description.isNullOrBlank()) {
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("ABOUT THIS PLAN", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(plan.description, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }
        when {
            loading -> Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().weight(1f).padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    Text("Tap to try again", Modifier.clickable(onClick = onRetry).padding(12.dp))
                }
            }
            exercises.isEmpty() -> Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) { Text("No exercises in this plan yet.") }
            else -> LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(exercises, key = { it.id }) { exercise ->
                    Card(Modifier.fillMaxWidth()) {
                        Box(Modifier.fillMaxWidth().padding(10.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ExerciseThumbnail(exercise.imageUrl, modifier = Modifier.size(58.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(exercise.name, fontWeight = FontWeight.Medium, maxLines = 2)
                                    Text("${exercise.sets} sets · ${exercise.reps} reps · ${exercise.weight} kg", fontSize = 12.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (canEdit) IconButton(
                                        onClick = {
                                            selectedEditExercise = exercise
                                            editSets = exercise.sets
                                            editReps = exercise.reps
                                            editWeight = exercise.weight
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) { Icon(Icons.Default.Edit, contentDescription = "Edit exercise", modifier = Modifier.size(20.dp)) }
                                    if (canEdit) IconButton(
                                        onClick = { onDeleteExercise(exercise) },
                                        modifier = Modifier.size(40.dp)
                                    ) { Icon(Icons.Default.Delete, contentDescription = "Remove exercise", modifier = Modifier.size(20.dp)) }
                                    IconButton(
                                        onClick = { onShowExerciseInfo(exercise) },
                                        modifier = Modifier.size(40.dp)
                                    ) { Icon(Icons.Default.Info, contentDescription = "Exercise information", modifier = Modifier.size(20.dp)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (editing) AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text("Edit workout plan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Plan name") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("Description") })
                Text("Visibility")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("PUBLIC", "FOLLOWERS_ONLY", "PRIVATE").forEach { option ->
                        FilterChip(visibility == option, onClick = { visibility = option }, label = { Text(option.replace('_', ' ').lowercase().toCategoryLabel()) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSavePlan(plan.copy(name = name.trim(), description = description, visibility = visibility)); editing = false }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } }
    )
    selectedEditExercise?.let { exercise ->
        AlertDialog(
            onDismissRequest = { selectedEditExercise = null },
            title = { Text("Edit ${exercise.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExerciseValueControl("Sets", editSets.toString(), true, onDecrease = { if (editSets > 0) editSets-- }, onIncrease = { editSets++ })
                    ExerciseValueControl("Reps", editReps.toString(), true, onDecrease = { if (editReps > 0) editReps-- }, onIncrease = { editReps++ })
                    ExerciseValueControl("Weight (kg)", editWeight.toString(), true, onDecrease = { if (editWeight >= 2.5) editWeight -= 2.5 }, onIncrease = { editWeight += 2.5 })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateExercise(exercise.copy(sets = editSets, reps = editReps, weight = editWeight))
                    selectedEditExercise = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { selectedEditExercise = null }) { Text("Cancel") } }
        )
    }
    if (confirmingDelete) AlertDialog(
        onDismissRequest = { confirmingDelete = false },
        title = { Text("Delete workout plan?") },
        text = { Text("This will delete the plan and its exercises.") },
        confirmButton = { TextButton(onClick = { confirmingDelete = false; onDeletePlan() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("Cancel") } }
    )
}

@Composable
private fun WorkoutPlanCreatePage(
    modifier: Modifier,
    planName: String,
    onPlanNameChange: (String) -> Unit,
    planDescription: String,
    onPlanDescriptionChange: (String) -> Unit,
    addingToExistingPlan: Boolean,
    searchText: String,
    onSearchChange: (String) -> Unit,
    filters: Map<String, String>,
    onFilterChange: (String, String?) -> Unit,
    exercises: List<ExerciseItem>,
    loading: Boolean,
    error: String?,
    addError: String?,
    retry: () -> Unit,
    addingExerciseId: String?,
    addedExerciseIds: Set<String>,
    addedDetails: Map<String, PlanExerciseDetail>,
    draftSettings: Map<String, ExerciseSettings>,
    onDraftChange: (String, ExerciseSettings) -> Unit,
    updatingDetailId: String?,
    onUpdateDetail: (PlanExerciseDetail) -> Unit,
    onBack: () -> Unit,
    onAddExercise: (ExerciseItem) -> Unit
) {
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(if (addingToExistingPlan) "Add exercises" else "Create workout", fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }
        if (!addingToExistingPlan) {
            OutlinedTextField(
                value = planName,
                onValueChange = onPlanNameChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                label = { Text("Workout plan name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
            OutlinedTextField(
                value = planDescription,
                onValueChange = onPlanDescriptionChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                label = { Text("About this plan") },
                placeholder = { Text("Describe your goal, focus, or who this plan is for") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(16.dp)
            )
        }
        OutlinedTextField(
            value = searchText,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            placeholder = { Text("Search exercise name") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true
        )
                Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            exerciseFilterGroups.forEach { group ->
                ExerciseFilterDropdown(
                    group = group,
                    selectedValue = filters[group.queryKey],
                    onSelected = { onFilterChange(group.queryKey, it) }
                )
            }
        }
if (addError != null) {
            Text(
                addError,
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp
            )
        }
        when {
            loading -> Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> Box(
                Modifier.fillMaxSize().weight(1f).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    Text("Tap to try again", Modifier.clickable(onClick = retry).padding(12.dp))
                }
            }
            exercises.isEmpty() -> Box(
                Modifier.fillMaxSize().weight(1f).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No exercises found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(exercises, key = { it.id }) { exercise ->
                    ExerciseCard(
                        exercise = exercise,
                        adding = addingExerciseId == exercise.id,
                        added = exercise.id in addedExerciseIds,
                        enabled = addingExerciseId == null && exercise.id !in addedExerciseIds,
                        detail = addedDetails[exercise.id],
                        draft = draftSettings[exercise.id] ?: ExerciseSettings(),
                        onDraftChange = { onDraftChange(exercise.id, it) },
                        saving = updatingDetailId == exercise.id,
                        onUpdateDetail = onUpdateDetail,
                        onAdd = { onAddExercise(exercise) }
                    )
                }
            }
        }
    }
}

@Composable

private fun ExerciseFilterDropdown(
    group: ExerciseFilterGroup,
    selectedValue: String?,
    onSelected: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selectedValue != null,
            onClick = { expanded = true },
            label = {
                Text(selectedValue?.toCategoryLabel() ?: group.title, maxLines = 1)
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = Color(0xFFD9C7F2)
            )
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Any " + group.title.lowercase()) },
                onClick = {
                    onSelected(null)
                    expanded = false
                }
            )
            group.options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.toCategoryLabel()) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun ExerciseCard(
    exercise: ExerciseItem,
    adding: Boolean,
    added: Boolean,
    enabled: Boolean,
    detail: PlanExerciseDetail?,
    draft: ExerciseSettings,
    onDraftChange: (ExerciseSettings) -> Unit,
    saving: Boolean,
    onUpdateDetail: (PlanExerciseDetail) -> Unit,
    onAdd: () -> Unit
) {
    val context = LocalContext.current
    val tokenManager = remember(context) { SecureTokenManager(context) }
    val scope = rememberCoroutineScope()
    var showInfo by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<ExerciseApiDetails?>(null) }
    var infoLoading by remember { mutableStateOf(false) }
    var infoError by remember { mutableStateOf<String?>(null) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExerciseThumbnail(exercise.imageUrl)
                Column(Modifier.weight(1f)) {
                    Text(exercise.name, fontWeight = FontWeight.Medium)
                    val summary = listOf(exercise.level, exercise.category, exercise.muscles)
                        .filter { it.isNotBlank() }.joinToString(" · ")
                    if (summary.isNotBlank()) {
                        Text(summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(
                    onClick = {
                        showInfo = true
                        if (info == null && !infoLoading) {
                            scope.launch {
                                infoLoading = true
                                infoError = null
                                try {
                                    val token = tokenManager.getAccessToken()
                                        ?: throw IllegalStateException("Please log in to view exercise details.")
                                    info = withContext(Dispatchers.IO) {
                                        loadExerciseDetails(exercise.id, token)
                                    }
                                } catch (e: Exception) {
                                    infoError = e.message ?: "Could not load exercise details."
                                } finally {
                                    infoLoading = false
                                }
                            }
                        }
                    }
                ) {
                    Icon(Icons.Default.Info, contentDescription = "Exercise information")
                }
                if (detail == null) {
                    Button(
                        onClick = onAdd,
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD9C7F2),
                            contentColor = Color.Black
                        )
                    ) {
                        Text(if (adding) "Adding…" else if (added) "Added" else "Add")
                    }
                } else {
                    Text("Added", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                }
            }

            val values = detail?.let { ExerciseSettings(it.sets, it.reps, it.weight) } ?: draft
            Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExerciseValueControl(
                        label = "Sets",
                        value = values.sets.toString(),
                        enabled = !saving,
                        modifier = Modifier.weight(1f),
                        onDecrease = {
                            if (values.sets > 0) { if (detail != null) onUpdateDetail(detail.copy(sets = values.sets - 1)) else onDraftChange(draft.copy(sets = values.sets - 1)) }
                        },
                        onIncrease = { if (detail != null) onUpdateDetail(detail.copy(sets = values.sets + 1)) else onDraftChange(draft.copy(sets = values.sets + 1)) }
                    )
                    ExerciseValueControl(
                        label = "Reps",
                        value = values.reps.toString(),
                        enabled = !saving,
                        modifier = Modifier.weight(1f),
                        onDecrease = {
                            if (values.reps > 0) { if (detail != null) onUpdateDetail(detail.copy(reps = values.reps - 1)) else onDraftChange(draft.copy(reps = values.reps - 1)) }
                        },
                        onIncrease = { if (detail != null) onUpdateDetail(detail.copy(reps = values.reps + 1)) else onDraftChange(draft.copy(reps = values.reps + 1)) }
                    )
                    ExerciseValueControl(
                        label = "Weight",
                        value = values.weight.toString(),
                        enabled = !saving,
                        modifier = Modifier.weight(1f),
                        onDecrease = {
                            if (values.weight >= 2.5) { if (detail != null) onUpdateDetail(detail.copy(weight = values.weight - 2.5)) else onDraftChange(draft.copy(weight = values.weight - 2.5)) }
                        },
                        onIncrease = { if (detail != null) onUpdateDetail(detail.copy(weight = values.weight + 2.5)) else onDraftChange(draft.copy(weight = values.weight + 2.5)) }
                    )
                }
                if (saving) {
                    Text("Saving…", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
        }
    }

    if (showInfo) {
        ExerciseInfoDialog(
            exercise = exercise,
            details = info,
            loading = infoLoading,
            error = infoError,
            onDismiss = { showInfo = false }
        )
    }
}

@Composable
private fun ExerciseValueControl(
    label: String,
    value: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = onDecrease,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) { Text("−") }
            Text(value, fontSize = 12.sp, maxLines = 1)
            TextButton(
                onClick = onIncrease,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) { Text("+") }
        }
    }
}

@Composable
private fun ExerciseInfoDialog(
    exercise: ExerciseItem,
    details: ExerciseApiDetails?,
    loading: Boolean,
    error: String?,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 680.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        details?.name ?: exercise.name,
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    IconButton(onClick = onDismiss) { Text("X", fontWeight = FontWeight.Bold) }
                }
                ExerciseThumbnail(
                    details?.images?.firstOrNull() ?: exercise.imageUrl,
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                )
                when {
                    loading -> Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                    details != null -> {
                        Text("Equipment: " + details.equipment.ifBlank { "Not specified" })
                        Text("Difficulty: " + details.level.ifBlank { "Not specified" })
                        Text("Exercise type: " + details.category.ifBlank { "Not specified" })
                        Text(
                            "Muscles: " + listOf(details.primaryMuscles, details.secondaryMuscles)
                                .filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Not specified" }
                        )
                        if (details.force.isNotBlank()) Text("Force: " + details.force)
                        if (details.instructions.isNotEmpty()) {
                            Text("Instructions", fontWeight = FontWeight.SemiBold)
                            Text(details.instructions.mapIndexed { i, text ->
                                (i + 1).toString() + ". " + text
                            }  .joinToString("\n"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseThumbnail(
    path: String?,
    modifier: Modifier = Modifier.size(66.dp),
    cornerRadius: Dp = 10.dp
) {
    val bitmap by produceState<Bitmap?>(null, path) {
        value = if (path.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            try {
                val imageUrl = if (path.startsWith("http")) path else API_BASE_URL + "/" + path.trimStart('/')
                val connection = URL(imageUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                connection.inputStream.use { BitmapFactory.decodeStream(it) }
            } catch (_: Exception) {
                null
            }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap!!.asImageBitmap(),
            contentDescription = "Exercise image",
            modifier = modifier.clip(RoundedCornerShape(cornerRadius)),
            contentScale = ContentScale.Crop
        )
    } else {
        Surface(
            modifier.clip(RoundedCornerShape(cornerRadius)),
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.FitnessCenter, contentDescription = null)
            }
        }
    }
}

@Composable
private fun PlanCoverThumbnail(planId: String, token: String) {
    var imageUrl by remember(planId) { mutableStateOf<String?>(null) }
    LaunchedEffect(planId, token) {
        imageUrl = withContext(Dispatchers.IO) {
            runCatching {
                val exercises = apiRequest("GET", "/api/workout-templates/$planId", token)
                    .optJSONObject("data")?.optJSONArray("exercise")
                exercises?.optJSONObject(0)?.optJSONArray("images")?.optString(0)
                    ?.takeIf { it.isNotBlank() && it != "null" }
            }.getOrNull()
        }
    }
    ExerciseThumbnail(imageUrl, Modifier.size(58.dp), cornerRadius = 10.dp)
}

private fun String.toCategoryLabel(): String =
    split(" ").joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }

private fun loadPlans(query: String, token: String, currentUserId: String): List<PlanRow> {
    val data = apiRequest("GET", "/api/workout-templates" + query, token)
        .optJSONArray("data") ?: return emptyList()
    val rows = List(data.length()) { i ->
        val plan = data.getJSONObject(i)
        val creator = plan.optJSONObject("creator")
        PlanRow(
            id = plan.optString("id"),
            name = plan.optString("name", "Untitled plan"),
            count = plan.optInt("exerciseCount", plan.optJSONArray("details")?.length() ?: 0),
            creator = creator?.optString("name")?.takeIf { it.isNotBlank() && it != "null" },
            creatorId = creator?.optString("id")?.takeIf { it.isNotBlank() && it != "null" },
            description = plan.optString("description").takeIf { it.isNotBlank() && it != "null" },
            visibility = plan.optString("visibility")
        )
    }
    return if (query.isBlank()) {
        rows.filter { it.visibility == "PUBLIC" && it.creatorId != currentUserId }
    } else rows
}

private fun loadPlanExercises(planId: String, token: String): List<PlanExerciseDetail> {
    val items = apiRequest("GET", "/api/workout-templates/" + planId, token)
        .optJSONObject("data")?.optJSONArray("exercise") ?: JSONArray()
    return List(items.length()) { index ->
        val item = items.getJSONObject(index)
        val images = item.optJSONArray("images")
        PlanExerciseDetail(
            id = item.optString("id"),
            exerciseId = item.optString("exerciseId"),
            sets = item.optInt("sets"),
            reps = item.optInt("reps"),
            weight = item.optDouble("weight", 0.0),
            name = item.optString("name", "Exercise"),
            imageUrl = images?.optString(0)?.takeIf { it.isNotBlank() && it != "null" }
        )
    }
}

private fun updateWorkoutPlan(plan: PlanRow, token: String) {
    apiRequest(
        "PUT",
        "/api/workout-templates/" + plan.id,
        token,
        JSONObject()
            .put("name", plan.name)
            .put("description", plan.description ?: "")
            .put("visibility", plan.visibility)
    )
}

private fun deleteWorkoutPlan(planId: String, token: String) {
    apiRequest("DELETE", "/api/workout-templates/" + planId, token)
}

private fun deletePlanExercise(detailId: String, token: String) {
    apiRequest("DELETE", "/api/workout-template-details/" + detailId, token)
}

private fun searchExercises(search: String, filters: Map<String, String>, token: String): List<ExerciseItem> {
    val params = filters.toMutableMap()
    if (search.isNotBlank()) params["name"] = search
    params["limit"] = "100"
    val query = params.entries.joinToString("&") { (key, value) ->
        URLEncoder.encode(key, StandardCharsets.UTF_8.name()) + "=" +
            URLEncoder.encode(value, StandardCharsets.UTF_8.name())
    }
    val data = apiRequest("GET", "/api/exercises?" + query, token)
        .optJSONArray("data") ?: return emptyList()
    return List(data.length()) { index ->
        val item = data.getJSONObject(index)
        val images = item.optJSONArray("images")
        val muscles = item.optJSONArray("primaryMuscles")?.join(", ") ?: ""
        ExerciseItem(
            id = item.optString("id"),
            name = item.optString("name", "Untitled exercise"),
            level = item.optString("level"),
            category = item.optString("category"),
            muscles = muscles,
            imageUrl = images?.optString(0)?.takeIf { it.isNotBlank() && it != "null" }
        )
    }
}
private fun createWorkoutPlan(token: String, name: String, description: String): String {
    if (name.isBlank()) throw IllegalStateException("Enter a workout plan name first.")
    val response = apiRequest(
        "POST",
        "/api/workout-templates",
        token,
        JSONObject().put("name", name).put("description", description).put("visibility", "PUBLIC")
    )
    return response.optJSONObject("data")?.optString("id")
        ?.takeIf { it.isNotBlank() && it != "null" }
        ?: throw IllegalStateException("The plan was created, but no plan ID was returned.")
}

private fun addExerciseToPlan(templateId: String, exercise: ExerciseItem, settings: ExerciseSettings, token: String): PlanExerciseDetail {
    val exerciseId = exercise.id
    apiRequest(
        "POST",
        "/api/workout-template-details/" + templateId,
        token,
        JSONObject().put("exerciseId", exerciseId)
    )
    val items = apiRequest("GET", "/api/workout-templates/" + templateId, token)
        .optJSONObject("data")?.optJSONArray("exercise") ?: JSONArray()
    val item = (0 until items.length())
        .map { items.getJSONObject(it) }
        .firstOrNull { it.optString("exerciseId") == exerciseId }
        ?: throw IllegalStateException("Exercise was added, but its plan details could not be loaded.")
    val detail = PlanExerciseDetail(
        id = item.optString("id"),
        exerciseId = item.optString("exerciseId"),
        sets = settings.sets,
        reps = settings.reps,
        weight = settings.weight,
        name = exercise.name,
        imageUrl = exercise.imageUrl
    )
    saveExerciseDetail(detail, token)
    return detail
}

private fun saveExerciseDetail(detail: PlanExerciseDetail, token: String) {
    apiRequest(
        "PUT",
        "/api/workout-template-details/" + detail.id,
        token,
        JSONObject()
            .put("sets", detail.sets)
            .put("reps", detail.reps)
            .put("weight", detail.weight)
    )
}

private fun loadExerciseDetails(exerciseId: String, token: String): ExerciseApiDetails {
    val exercise = apiRequest("GET", "/api/exercises/" + exerciseId, token)
        .optJSONObject("data") ?: throw IllegalStateException("Exercise details were empty.")
    fun values(key: String): List<String> {
        val array = exercise.optJSONArray(key) ?: return emptyList()
        return List(array.length()) { array.optString(it) }.filter { it.isNotBlank() && it != "null" }
    }
    return ExerciseApiDetails(
        name = exercise.optString("name"),
        force = exercise.optString("force").takeUnless { it == "null" }.orEmpty(),
        equipment = exercise.optString("equipment").takeUnless { it == "null" }.orEmpty(),
        level = exercise.optString("level"),
        category = exercise.optString("category"),
        primaryMuscles = values("primaryMuscles").joinToString(", "),
        secondaryMuscles = values("secondaryMuscles").joinToString(", "),
        images = values("images"),
        instructions = values("instructions")
    )
}
private fun apiRequest(method: String, path: String, token: String, body: JSONObject? = null): JSONObject {
    val connection = URL(API_BASE_URL + path).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = method
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.setRequestProperty("Authorization", "Bearer " + token)
        connection.setRequestProperty("Accept", "application/json")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
        }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val response = if (responseText.isBlank()) JSONObject() else JSONObject(responseText)
        if (status !in 200..299) {
            throw IllegalStateException(
                response.optString("message").ifBlank { "Request failed (HTTP " + status + ")." }
            )
        }
        return response
    } finally {
        connection.disconnect()
    }
}
