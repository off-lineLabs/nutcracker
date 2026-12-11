package com.offlinelabs.nutcracker.ui.screens.exercise

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.ExternalExercise
import com.offlinelabs.nutcracker.data.service.ExternalExerciseService
import com.offlinelabs.nutcracker.ui.components.AppTopBar
import com.offlinelabs.nutcracker.ui.components.dialogs.ExternalExerciseDetailsDialog
import com.offlinelabs.nutcracker.ui.components.muscleLabel
import com.offlinelabs.nutcracker.ui.components.rememberMuscleLabeler
import com.offlinelabs.nutcracker.ui.navigation.AppNavigator
import kotlinx.coroutines.delay

private val EquipmentOptions = listOf(
    "body only", "dumbbell", "barbell", "kettlebells", "machine",
    "cable", "bands", "medicine ball", "exercise ball", "foam roll",
    "e-z curl bar", "other"
)

private val MuscleOptions = listOf(
    "abdominals", "abductors", "adductors", "biceps", "calves",
    "chest", "forearms", "glutes", "hamstrings", "lats",
    "lower back", "middle back", "neck", "quadriceps",
    "shoulders", "traps", "triceps"
)

/**
 * Search of the exercise database as a full screen (S-024). The query and the two filters are saved
 * across rotation; the results live as long as the screen does, so the details dialog (shown over
 * it) can come and go without losing them. Picking "Add" in the details hands the exercise to the
 * dashboard (through [ExerciseFlowController]) and leaves this screen.
 */
@Composable
fun ExerciseSearchScreen(controller: ExerciseFlowController, navigator: AppNavigator) {
    val context = LocalContext.current
    val service = remember(context) { (context.applicationContext as FoodLogApplication).externalExerciseService }
    val keyboardController = LocalSoftwareKeyboardController.current

    var query by rememberSaveable { mutableStateOf("") }
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var muscle by rememberSaveable { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<ExternalExercise>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var matchCount by remember { mutableIntStateOf(0) }
    // The exercise whose details are open (its id survives rotation; the result list is looked up again)
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(query, equipment, muscle) {
        isLoading = true
        delay(300) // debounce typing
        val matches = filterExternalExercises(service.getAllExercises(), ExerciseSearchFilters(query, equipment, muscle))
        matchCount = matches.size
        results = if (shouldListResults(matches.size, query)) matches else emptyList()
        isLoading = false
    }

    Scaffold(
        topBar = { AppTopBar(title = stringResource(R.string.search_exercise_database), onBack = { navigator.back() }) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.search_exercises_placeholder)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() })
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterMenuChip(
                    selected = equipment,
                    placeholder = stringResource(R.string.equipment),
                    options = EquipmentOptions,
                    optionLabel = { it.replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { equipment = it }
                )
                FilterMenuChip(
                    selected = muscle,
                    placeholder = stringResource(R.string.primary_muscle),
                    options = MuscleOptions,
                    optionLabel = { muscleLabel(it) },
                    onSelect = { muscle = it }
                )
            }

            if (matchCount > MANY_RESULTS) {
                Text(
                    text = stringResource(R.string.search_found_exercises, matchCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) {
                val hint: String? = when {
                    isLoading -> null
                    results.isNotEmpty() -> null
                    query.length < 3 && matchCount > MANY_RESULTS -> stringResource(R.string.search_too_many_results, matchCount)
                    query.length < 3 && matchCount == 0 && query.isEmpty() -> stringResource(R.string.search_use_filters)
                    query.length >= 3 -> stringResource(R.string.search_no_exercises_found)
                    else -> stringResource(R.string.no_exercises_found)
                }
                when {
                    isLoading && results.isEmpty() -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    results.isNotEmpty() -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(results, key = { it.id }) { exercise ->
                            ExternalExerciseCard(exercise, service) { detailsId = exercise.id }
                        }
                    }
                    hint != null -> Column(
                        modifier = Modifier.align(Alignment.Center).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.provided_by),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/wrkout/exercises.json".toUri()))
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = stringResource(R.string.wrkout),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    results.firstOrNull { it.id == detailsId }?.let { exercise ->
        ExternalExerciseDetailsDialog(
            exercise = exercise,
            externalExerciseService = service,
            onBack = { detailsId = null },
            onImport = {
                detailsId = null
                controller.events.post(ExerciseFlowEvent.Import(exercise))
                navigator.back()
            }
        )
    }
}

/** A filter chip with a dropdown of [options]; choosing the selected one again clears it. */
@Composable
private fun FilterMenuChip(
    selected: String?,
    placeholder: String,
    options: List<String>,
    optionLabel: @Composable (String) -> String,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected != null,
            onClick = { expanded = !expanded },
            label = { Text(selected?.let { optionLabel(it) } ?: placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = if (selected != null) {
                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
            } else null,
            trailingIcon = {
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 200.dp).heightIn(max = 360.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelect(if (option == selected) null else option)
                        expanded = false
                    },
                    leadingIcon = if (option == selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun ExternalExerciseCard(exercise: ExternalExercise, service: ExternalExerciseService, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (exercise.images.isNotEmpty()) {
                AsyncImage(
                    model = service.getImageUrl(exercise.images.first()),
                    contentDescription = stringResource(R.string.exercise_image),
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.FitnessCenter,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.pair_dot_format, exercise.category, exercise.equipment ?: stringResource(R.string.search_no_equipment)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (exercise.primaryMuscles.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.search_exercise_muscles,
                            exercise.primaryMuscles.joinToString(", ", transform = rememberMuscleLabeler())
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
