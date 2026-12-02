package com.qrlens.dip.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qrlens.dip.settings.SettingsViewModel
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.CharcoalBlack
import com.qrlens.dip.ui.theme.ElectricYellow
import com.qrlens.dip.ui.theme.MonoCodeStyle

@Composable
fun CustomSearchEnginesScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val engines by viewModel.searchEngines.collectAsStateWithLifecycle()
    var editingEngine by remember { mutableStateOf<SearchEngineEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    BackHandler { onNavigateBack() }

    if (showAddDialog || editingEngine != null) {
        SearchEngineEditorDialog(
            initial = editingEngine,
            onDismiss = {
                showAddDialog = false
                editingEngine = null
            },
            onSave = { entity ->
                viewModel.saveSearchEngine(entity)
                showAddDialog = false
                editingEngine = null
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            MinimalHeaderBar(
                title = "Search Engines",
                onBack = onNavigateBack,
                backTestTag = "search_engines_back_button"
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                shape = CircleShape,
                containerColor = ElectricYellow,
                contentColor = CharcoalBlack,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("add_search_engine_fab")
            ) {
                Icon(QRLensIcons.Add, contentDescription = "Add search engine")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "Select your default product lookup website or add custom URL templates containing {barcode}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                items(engines, key = { it.id }) { engine ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            width = if (engine.isDefault) 1.5.dp else 1.dp,
                            color = if (engine.isDefault) ElectricYellow else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { viewModel.setDefaultSearchEngine(engine.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = engine.isDefault,
                                onClick = { viewModel.setDefaultSearchEngine(engine.id) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = ElectricYellow,
                                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp)
                            ) {
                                Text(engine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = engine.urlTemplate,
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingEngine = engine }) {
                                Icon(QRLensIcons.Edit, contentDescription = "Edit provider")
                            }
                            if (engines.size > 1) {
                                IconButton(onClick = { viewModel.deleteSearchEngine(engine) }) {
                                    Icon(QRLensIcons.DeleteOutline, contentDescription = "Delete provider")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchEngineEditorDialog(
    initial: SearchEngineEntity?,
    onDismiss: () -> Unit,
    onSave: (SearchEngineEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var template by remember { mutableStateOf(initial?.urlTemplate ?: "https://example.com/search?q={barcode}") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ElectricYellow,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = ElectricYellow,
        cursorColor = ElectricYellow
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(if (initial == null) "Add Search Engine" else "Edit Search Engine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Provider Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_engine_name_input")
                )
                OutlinedTextField(
                    value = template,
                    onValueChange = {
                        template = it
                        errorMsg = null
                    },
                    label = { Text("URL Template") },
                    supportingText = { Text("Include {barcode} where the scanned code should go.") },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_engine_template_input")
                )
                if (SearchUrlBuilder.validateTemplate(template) is TemplateValidationResult.Valid) {
                    Text(
                        text = "Preview: ${SearchUrlBuilder.buildSearchUrl(template, "9780134685991")}",
                        style = MonoCodeStyle,
                        color = ElectricYellow
                    )
                }
                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        errorMsg = "Provider name is required."
                        return@Button
                    }
                    when (val validation = SearchUrlBuilder.validateTemplate(template)) {
                        is TemplateValidationResult.Invalid -> {
                            errorMsg = validation.message
                        }
                        TemplateValidationResult.Valid -> {
                            onSave(
                                SearchEngineEntity(
                                    id = initial?.id ?: 0L,
                                    name = trimmedName,
                                    urlTemplate = template.trim(),
                                    isDefault = initial?.isDefault ?: false,
                                    isCustom = true
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricYellow,
                    contentColor = CharcoalBlack
                ),
                modifier = Modifier.testTag("save_search_engine_button")
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
