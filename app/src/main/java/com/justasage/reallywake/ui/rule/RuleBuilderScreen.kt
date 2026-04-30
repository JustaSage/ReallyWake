package com.justasage.reallywake.ui.rule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.justasage.reallywake.core.rule.RuleNode
import com.justasage.reallywake.core.rule.addChildAt
import com.justasage.reallywake.core.rule.newUuid
import com.justasage.reallywake.core.rule.removeNode
import com.justasage.reallywake.core.rule.replaceNode
import com.justasage.reallywake.core.rule.subtitle
import com.justasage.reallywake.core.rule.title
import com.justasage.reallywake.core.rule.toggleOp

/**
 * Material You rule-tree editor. Renders [root] as a recursive [LazyColumn] of
 * cards: composites in `primaryContainer`, NOT in `errorContainer`, leaves in
 * an elevated surface. The FAB launches [ConditionPickerSheet] which produces
 * a new leaf to append to the active composite.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleBuilderScreen(
    initialRoot: RuleNode,
    onSave: (RuleNode) -> Unit,
    onBack: () -> Unit,
) {
    var root by rememberSaveable(stateSaver = RuleNodeSaver) { mutableStateOf(initialRoot) }
    var pickerTargetCompositeId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Wake-up rule") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    FilledTonalButton(onClick = { onSave(root) }) { Text("Save") }
                    Spacer(Modifier.width(8.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { pickerTargetCompositeId = root.id },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Add condition") },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            renderNode(
                node = root,
                depth = 0,
                onChange = { updated -> root = root.replaceNode(updated.id, updated) },
                onAddChild = { compositeId -> pickerTargetCompositeId = compositeId },
                onDelete = { id -> root.removeNode(id)?.let { root = it } },
                onWrapNot = { id ->
                    val target = findNode(root, id) ?: return@renderNode
                    root = root.replaceNode(id, RuleNode.Composite.Not(newUuid(), target))
                },
            )
        }
    }

    if (pickerTargetCompositeId != null) {
        ConditionPickerSheet(
            onPicked = { leaf ->
                val targetId = pickerTargetCompositeId!!
                root = root.addChildAt(targetId, leaf)
                pickerTargetCompositeId = null
            },
            onDismiss = { pickerTargetCompositeId = null },
        )
    }
}

private fun findNode(root: RuleNode, id: String): RuleNode? {
    if (root.id == id) return root
    return when (root) {
        is RuleNode.Composite.And -> root.children.firstNotNullOfOrNull { findNode(it, id) }
        is RuleNode.Composite.Or -> root.children.firstNotNullOfOrNull { findNode(it, id) }
        is RuleNode.Composite.Not -> findNode(root.child, id)
        is RuleNode.Leaf -> null
    }
}

private fun LazyListScope.renderNode(
    node: RuleNode,
    depth: Int,
    onChange: (RuleNode) -> Unit,
    onAddChild: (compositeId: String) -> Unit,
    onDelete: (id: String) -> Unit,
    onWrapNot: (id: String) -> Unit,
) {
    when (node) {
        is RuleNode.Composite.And, is RuleNode.Composite.Or -> {
            val composite = node as RuleNode.Composite
            item(key = node.id) {
                CompositeCard(
                    isAnd = node is RuleNode.Composite.And,
                    depth = depth,
                    childCount = composite.children.size,
                    onToggleOp = { onChange((node as RuleNode.Composite).toggleOp()) },
                    onWrapNot = { onWrapNot(node.id) },
                    onAddChild = { onAddChild(node.id) },
                    onDelete = if (depth > 0) ({ onDelete(node.id) }) else null,
                )
            }
            composite.children.forEach { child ->
                renderNode(child, depth + 1, onChange, onAddChild, onDelete, onWrapNot)
            }
        }
        is RuleNode.Composite.Not -> {
            item(key = node.id) {
                NotCard(
                    depth = depth,
                    onUnwrap = { onChange(node.child) },
                    onDelete = if (depth > 0) ({ onDelete(node.id) }) else null,
                )
            }
            renderNode(node.child, depth + 1, onChange, onAddChild, onDelete, onWrapNot)
        }
        is RuleNode.Leaf -> item(key = node.id) {
            LeafCard(
                node = node,
                depth = depth,
                onWrapNot = { onWrapNot(node.id) },
                onDelete = { onDelete(node.id) },
            )
        }
    }
}

@Composable
private fun CompositeCard(
    isAnd: Boolean,
    depth: Int,
    childCount: Int,
    onToggleOp: () -> Unit,
    onWrapNot: () -> Unit,
    onAddChild: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 16).dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = isAnd,
                onClick = { if (!isAnd) onToggleOp() },
                label = { Text("AND") },
                leadingIcon = if (isAnd) {
                    { Icon(Icons.Filled.Check, null) }
                } else null,
            )
            FilterChip(
                selected = !isAnd,
                onClick = { if (isAnd) onToggleOp() },
                label = { Text("OR") },
                leadingIcon = if (!isAnd) {
                    { Icon(Icons.Filled.Check, null) }
                } else null,
            )
            Spacer(Modifier.width(4.dp))
            Text("$childCount child${if (childCount == 1) "" else "ren"}")
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onWrapNot) {
                Icon(Icons.Filled.Block, contentDescription = "Wrap in NOT")
            }
            IconButton(onClick = onAddChild) {
                Icon(Icons.Filled.Add, contentDescription = "Add child")
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete")
                }
            }
        }
    }
}

@Composable
private fun NotCard(
    depth: Int,
    onUnwrap: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 16).dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Block, null)
            Spacer(Modifier.width(8.dp))
            Text("NOT", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onUnwrap) { Text("Unwrap") }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete")
                }
            }
        }
    }
}

@Composable
private fun LeafCard(
    node: RuleNode.Leaf,
    depth: Int,
    onWrapNot: () -> Unit,
    onDelete: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 16).dp),
    ) {
        ListItem(
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            leadingContent = { Icon(node.icon(), null) },
            headlineContent = { Text(node.title()) },
            supportingContent = { Text(node.subtitle()) },
            trailingContent = {
                Row {
                    IconButton(onClick = onWrapNot) {
                        Icon(Icons.Filled.Block, contentDescription = "Wrap in NOT")
                    }
                    IconButton(onClick = { /* leaf editor sheet hooked up later */ }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete")
                    }
                }
            },
        )
    }
}
