package ai.opencode.feature.settings

import ai.opencode.core.R as CoreR
import ai.opencode.core.diagnostics.HidesFromScreenshots
import ai.opencode.core.ui.OpenCodeAlertDialog
import ai.opencode.core.ui.OpenCodeButtonRole
import ai.opencode.core.ui.OpenCodeIconButton
import ai.opencode.core.ui.OpenCodeIconButtonStyle
import ai.opencode.core.ui.OpenCodePrimaryButton
import ai.opencode.core.ui.OpenCodeSecondaryButton
import ai.opencode.core.ui.OpenCodeShape
import ai.opencode.core.ui.OpenCodeSheetHandle
import ai.opencode.core.ui.OpenCodeTextField
import ai.opencode.core.ui.OpenCodeTextFieldDefaults
import ai.opencode.core.ui.OpenCodeTextStyles
import ai.opencode.core.ui.OpenCodeTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.feature.settings.ConnectionsFeature.Action
import ai.opencode.feature.settings.ConnectionsFeature.CustomModelDraft
import ai.opencode.feature.settings.ConnectionsFeature.CustomProviderForm
import ai.opencode.feature.settings.serverdetails.TrayHeader
import ai.opencode.server.friendlyName
import ai.opencode.server.model.OpenCodeProviderProtocol
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val fetchedModelsShownAtFirst = 12

/** The sheet over Connections and Add Provider for adding or editing an OpenAI-compatible provider in the server's config. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CustomProviderSheet(state: ConnectionsFeature.State, send: (Action) -> Unit) {
    val form = state.customSheet ?: return
    HidesFromScreenshots()
    val busy by rememberUpdatedState(form.isBusy)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { value -> value != SheetValue.Hidden || !busy },
    )
    val scope = rememberCoroutineScope()
    val dismiss = { if (!busy) send(Action.CustomProviderDismissed) }
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = sheetState,
        containerColor = OpenCodeTheme.colors.groupedCanvas,
        dragHandle = { OpenCodeSheetHandle() },
        shape = OpenCodeShape.sheetTop,
    ) {
        Column(
            Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            TrayHeader(
                title = stringResource(if (form.isEditing) R.string.settings_connections_custom_edit_provider else R.string.settings_connections_custom_add_provider),
                subtitle = null,
                onClose = { if (!busy) scope.launch { sheetState.hide() }.invokeOnCompletion { dismiss() } },
                onBack = null,
            )
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    form.isLoadingConfig -> Waiting(stringResource(R.string.settings_connections_custom_loading_config))
                    form.loadError != null -> ConfigUnavailable(form.loadError, send)
                    else -> CustomProviderFormContent(state, form, send)
                }
            }
        }
    }
}

@Composable
private fun ConfigUnavailable(message: String, send: (Action) -> Unit) {
    ErrorLine(message)
    OpenCodePrimaryButton(stringResource(CoreR.string.common_try_again), onClick = { send(Action.CustomProviderOpened) }, modifier = Modifier.fillMaxWidth())
    OpenCodeSecondaryButton(
        text = stringResource(R.string.settings_connections_cancel),
        onClick = { send(Action.CustomProviderDismissed) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CustomProviderFormContent(state: ConnectionsFeature.State, form: CustomProviderForm, send: (Action) -> Unit) {
    // The key is a credential: it stays out of the store's state, and screenshots leave it out.
    var apiKey by remember { mutableStateOf("") }
    val busy = form.isBusy
    val creating = form.isCreating
    val editing = form.isEditing
    val focus = LocalFocusManager.current
    val hasKey = apiKey.isNotBlank() || (editing && form.hasStoredKey)
    Body(stringResource(if (editing) R.string.settings_connections_custom_edit_description else R.string.settings_connections_custom_description))
    OpenCodeTextField(
        value = form.providerID,
        onValueChange = { send(Action.CustomProviderIdChanged(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.settings_connections_custom_provider_id_label),
        placeholder = stringResource(R.string.settings_connections_custom_provider_id_placeholder),
        enabled = !busy,
        textStyle = OpenCodeTextFieldDefaults.textStyle.copy(textDirection = TextDirection.Ltr),
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Next,
        ),
    )
    OpenCodeTextField(
        value = form.displayName,
        onValueChange = { send(Action.CustomProviderNameChanged(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.settings_connections_custom_display_name_label),
        placeholder = stringResource(R.string.settings_connections_custom_display_name_placeholder),
        enabled = !busy,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Next,
        ),
    )
    Text(
        stringResource(R.string.settings_connections_custom_protocol_header),
        style = OpenCodeTextStyles.footnote,
        color = OpenCodeTheme.colors.secondaryText,
    )
    Card {
        OpenCodeProviderProtocol.entries.forEachIndexed { index, protocol ->
            if (index > 0) SettingsDivider(inset = true)
            PickRow(
                title = stringResource(protocolTitle(protocol)),
                description = null,
                picked = form.protocol == protocol,
                onClick = { if (!busy) send(Action.CustomProviderProtocolChanged(protocol)) },
            )
        }
    }
    OpenCodeTextField(
        value = form.baseURL,
        onValueChange = { send(Action.CustomProviderBaseURLChanged(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.settings_connections_custom_base_url_label),
        placeholder = stringResource(R.string.settings_connections_custom_base_url_placeholder),
        enabled = !busy,
        textStyle = OpenCodeTextFieldDefaults.textStyle.copy(textDirection = TextDirection.Ltr),
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Next,
        ),
    )
    OpenCodeTextField(
        value = apiKey,
        onValueChange = { apiKey = it },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.settings_connections_api_key),
        placeholder = if (editing) stringResource(R.string.settings_connections_custom_key_keep_placeholder) else null,
        enabled = !busy,
        textStyle = OpenCodeTextFieldDefaults.textStyle.copy(textDirection = TextDirection.Ltr),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
    )
    Text(
        stringResource(R.string.settings_connections_custom_models_header),
        style = OpenCodeTextStyles.footnote,
        color = OpenCodeTheme.colors.secondaryText,
    )
    form.models.forEachIndexed { index, draft ->
        ModelDraftCard(
            index = index,
            draft = draft,
            canRemove = form.models.size > 1 && !busy,
            enabled = !busy,
            send = send,
        )
    }
    OpenCodeSecondaryButton(
        text = stringResource(R.string.settings_connections_custom_add_model),
        onClick = { send(Action.AddCustomModelTapped) },
        modifier = Modifier.fillMaxWidth(),
        enabled = !busy,
    )
    val canFetch = !busy && !form.isFetchingModels && form.baseURL.isNotBlank() && hasKey
    OpenCodeSecondaryButton(
        onClick = { focus.clearFocus(); send(Action.FetchCustomModelsTapped(apiKey)) },
        modifier = Modifier.fillMaxWidth(),
        enabled = canFetch,
    ) {
        if (form.isFetchingModels) CircularProgressIndicator(Modifier.padding(end = 8.dp).size(16.dp), strokeWidth = 2.dp)
        Text(stringResource(R.string.settings_connections_custom_fetch_models), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    ErrorLine(form.fetchError)
    if (form.fetchedModels.isNotEmpty()) FetchedModels(form, send)
    ErrorLine(form.error)
    BusyButton(
        title = stringResource(if (editing) R.string.settings_connections_custom_save_changes else R.string.settings_connections_custom_create),
        busy = creating,
        enabled = form.providerID.isNotBlank() && form.baseURL.isNotBlank() && hasKey && !form.isFetchingModels && !form.isDeleting,
        onClick = {
            focus.clearFocus()
            send(Action.CustomProviderSubmitTapped(apiKey))
        },
    )
    OpenCodeSecondaryButton(
        text = stringResource(R.string.settings_connections_cancel),
        onClick = { send(Action.CustomProviderDismissed) },
        modifier = Modifier.fillMaxWidth(),
        enabled = !busy,
    )
    if (editing) {
        OpenCodeSecondaryButton(
            onClick = {
                focus.clearFocus()
                send(Action.CustomProviderDeleteTapped)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy && !form.isFetchingModels,
            role = OpenCodeButtonRole.Destructive,
        ) {
            if (form.isDeleting) CircularProgressIndicator(Modifier.padding(end = 8.dp).size(16.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.settings_connections_custom_delete), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    SettingsFooterText(stringResource(R.string.settings_connections_custom_footer, state.server.friendlyName))
    if (form.confirmDelete) DeleteConfirmation(form, send)
}

@Composable
private fun DeleteConfirmation(form: CustomProviderForm, send: (Action) -> Unit) {
    val name = form.displayName.trim().ifEmpty { form.providerID }
    OpenCodeAlertDialog(
        onDismissRequest = { send(Action.CustomProviderDeleteDismissed) },
        title = { Text(stringResource(R.string.settings_connections_custom_delete_title, name)) },
        text = { Text(stringResource(R.string.settings_connections_custom_delete_message)) },
        confirmButton = {
            TextButton(onClick = { send(Action.CustomProviderDeleteConfirmed) }) {
                Text(stringResource(CoreR.string.common_delete), color = OpenCodeTheme.colors.destructive)
            }
        },
        dismissButton = {
            TextButton(onClick = { send(Action.CustomProviderDeleteDismissed) }) {
                Text(stringResource(CoreR.string.common_cancel))
            }
        },
    )
}

private fun protocolTitle(protocol: OpenCodeProviderProtocol): Int = when (protocol) {
    OpenCodeProviderProtocol.ChatCompletions -> R.string.settings_connections_custom_protocol_chat
    OpenCodeProviderProtocol.Responses -> R.string.settings_connections_custom_protocol_responses
}

@Composable
private fun ModelDraftCard(index: Int, draft: CustomModelDraft, canRemove: Boolean, enabled: Boolean, send: (Action) -> Unit) {
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OpenCodeTextField(
                    value = draft.id,
                    onValueChange = { send(Action.CustomModelIdChanged(index, it)) },
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.settings_connections_custom_model_id_label),
                    placeholder = stringResource(R.string.settings_connections_custom_model_id_placeholder),
                    enabled = enabled,
                    textStyle = OpenCodeTextFieldDefaults.textStyle.copy(textDirection = TextDirection.Ltr),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next,
                    ),
                )
                OpenCodeIconButton(
                    symbol = SFSymbol.MinusCircleFill,
                    contentDescription = stringResource(R.string.settings_connections_custom_remove_model),
                    onClick = { send(Action.RemoveCustomModelTapped(index)) },
                    style = OpenCodeIconButtonStyle.Standard,
                    enabled = canRemove && enabled,
                )
            }
            OpenCodeTextField(
                value = draft.name,
                onValueChange = { send(Action.CustomModelNameChanged(index, it)) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.settings_connections_custom_model_name_label),
                placeholder = stringResource(R.string.settings_connections_custom_model_name_placeholder),
                enabled = enabled,
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
            )
        }
    }
}

@Composable
private fun FetchedModels(form: CustomProviderForm, send: (Action) -> Unit) {
    var showAll by remember(form.fetchedModels) { mutableStateOf(false) }
    val shown = if (showAll) form.fetchedModels else form.fetchedModels.take(fetchedModelsShownAtFirst)
    Text(
        stringResource(R.string.settings_connections_available_models),
        style = OpenCodeTextStyles.footnote,
        color = OpenCodeTheme.colors.secondaryText,
    )
    Card {
        shown.forEachIndexed { index, model ->
            if (index > 0) SettingsDivider(inset = true)
            PickRow(
                title = model.name,
                description = model.id.takeIf { it != model.name },
                picked = model.id in form.selectedFetchedIDs,
                several = true,
                onClick = { send(Action.CustomModelSelectionToggled(model.id)) },
            )
        }
        if (shown.size < form.fetchedModels.size) {
            SettingsDivider()
            SettingsRowFrame(onClick = { showAll = true }) {
                Text(
                    stringResource(R.string.settings_connections_show_all_models, form.fetchedModels.size),
                    style = SettingsText.title,
                    color = OpenCodeTheme.colors.accent,
                )
            }
        }
    }
    val selected = form.selectedFetchedIDs.size
    OpenCodePrimaryButton(
        onClick = { send(Action.AddSelectedCustomModelsTapped) },
        modifier = Modifier.fillMaxWidth(),
        enabled = selected > 0 && !form.isFetchingModels,
    ) {
        Text(
            stringResource(R.string.settings_connections_custom_add_selected, selected),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
