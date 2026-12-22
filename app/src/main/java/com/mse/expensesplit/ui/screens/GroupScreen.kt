package com.mse.expensesplit.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.mse.expensesplit.data.Expense
import com.mse.expensesplit.data.Group
import com.mse.expensesplit.data.GroupStore
import com.mse.expensesplit.data.Member
import com.mse.expensesplit.data.SettlementCalculator
import com.mse.expensesplit.ui.components.NumberInput
import com.mse.expensesplit.ui.components.PrimaryButton
import com.mse.expensesplit.ui.components.SecondaryButton
import com.mse.expensesplit.ui.components.SelectInput
import com.mse.expensesplit.ui.components.TextInput
import com.mse.expensesplit.ui.theme.Dimens
import com.mse.expensesplit.ui.theme.ExpenseSplitTheme
import java.text.NumberFormat
import java.util.Locale

private const val MEMBER_NAME_ERROR = "Enter a name to add a member."
private const val EXPENSE_TITLE_ERROR = "Enter an expense title."
private const val EXPENSE_AMOUNT_ERROR = "Enter a whole amount greater than zero."
private const val EXPENSE_PAYER_ERROR = "Select who paid."
private const val EXPENSE_PARTICIPANTS_ERROR = "Select at least one participant."

/**
 * One open group: its members, expenses, and settlement result showing
 * who should pay whom. Opened by tapping a group row on the home list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(
    groupId: String,
    onBack: () -> Unit = {}
) {
    val group = GroupStore.allGroups().firstOrNull { it.id == groupId }
    var showReceipt by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (showReceipt) "Receipt" else "Add expense") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                group == null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Group not found", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                showReceipt -> {
                    ReceiptContent(
                        group = group,
                        onAddExpense = { showReceipt = false }
                    )
                }
                else -> {
                    AddExpenseContent(
                        group = group,
                        onSaved = { showReceipt = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddExpenseContent(
    group: Group,
    onSaved: () -> Unit
) {
    var memberName by remember { mutableStateOf("") }
    var memberNameError by remember { mutableStateOf<String?>(null) }

    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var selectedPayerId by remember { mutableStateOf<String?>(null) }
    val selectedParticipants = remember { mutableStateListOf<String>() }

    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var payerError by remember { mutableStateOf<String?>(null) }
    var participantsError by remember { mutableStateOf<String?>(null) }

    val memberIds = group.members.map { it.id }.toSet()
    val selectedPayerName = group.members.firstOrNull { it.id == selectedPayerId }?.name

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.ScreenPadding)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = Dimens.spacingMd, bottom = Dimens.spacingMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingMd)
        ) {
            Text(
                text = group.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            FieldWithError(error = titleError) {
                TextInput(
                    label = "Expense title",
                    value = title,
                    onValueChange = {
                        title = it
                        titleError = null
                    }
                )
            }

            FieldWithError(error = amountError) {
                NumberInput(
                    label = "Amount (tomans)",
                    value = amount,
                    onValueChange = {
                        amount = it
                        amountError = null
                    }
                )
            }

            FieldWithError(error = payerError) {
                SelectInput(
                    label = "Payer",
                    options = group.members.map { it.name },
                    selectedOption = selectedPayerName,
                    onOptionSelected = { name ->
                        selectedPayerId = group.members.firstOrNull { it.name == name }?.id
                        payerError = null
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)) {
                Text(
                    text = "Split among",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Split equally among selected members.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                group.members.forEach { member ->
                    val checked = member.id in selectedParticipants
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.ButtonHeight)
                            .clickable {
                                if (checked) {
                                    selectedParticipants.remove(member.id)
                                } else {
                                    selectedParticipants.add(member.id)
                                }
                                if (selectedParticipants.isNotEmpty()) {
                                    participantsError = null
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked) {
                                    if (member.id !in selectedParticipants) {
                                        selectedParticipants.add(member.id)
                                    }
                                } else {
                                    selectedParticipants.remove(member.id)
                                }
                                if (selectedParticipants.isNotEmpty()) {
                                    participantsError = null
                                }
                            }
                        )
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (participantsError != null) {
                    ErrorText(participantsError!!)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacingSm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextInput(
                        label = "Member name",
                        value = memberName,
                        onValueChange = {
                            memberName = it
                            memberNameError = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "Add member",
                        onClick = {
                            val trimmed = memberName.trim()
                            if (trimmed.isEmpty()) {
                                memberNameError = MEMBER_NAME_ERROR
                            } else {
                                GroupStore.addMember(group.id, trimmed)
                                memberName = ""
                                memberNameError = null
                            }
                        }
                    )
                }
                if (memberNameError != null) {
                    ErrorText(memberNameError!!)
                }
            }
        }

        PrimaryButton(
            text = "Save expense",
            onClick = {
                val trimmedTitle = title.trim()
                val parsedAmount = amount.toLongOrNull()?.takeIf { it > 0L }
                val payer = group.members.firstOrNull { it.id == selectedPayerId }
                val participants = selectedParticipants.filter { it in memberIds }

                val newTitleError = if (trimmedTitle.isEmpty()) EXPENSE_TITLE_ERROR else null
                val newAmountError = if (parsedAmount == null) EXPENSE_AMOUNT_ERROR else null
                val newPayerError = if (payer == null) EXPENSE_PAYER_ERROR else null
                val newParticipantsError = if (participants.isEmpty()) EXPENSE_PARTICIPANTS_ERROR else null

                titleError = newTitleError
                amountError = newAmountError
                payerError = newPayerError
                participantsError = newParticipantsError

                if (newTitleError == null && newAmountError == null &&
                    newPayerError == null && newParticipantsError == null
                ) {
                    GroupStore.addExpense(
                        group.id,
                        Expense(
                            title = trimmedTitle,
                            amount = parsedAmount!!,
                            paidById = payer!!.id,
                            participantIds = participants
                        )
                    )
                    title = ""
                    amount = ""
                    selectedPayerId = null
                    selectedParticipants.clear()
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Box(modifier = Modifier.height(Dimens.ScreenPadding))
    }
}

@Composable
private fun ReceiptContent(
    group: Group,
    onAddExpense: () -> Unit
) {
    val memberNames = group.members.associate { it.id to it.name }
    val total = group.expenses.sumOf { it.amount }
    val transfers = SettlementCalculator.calculateTransfers(group.members, group.expenses)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.ScreenPadding)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = Dimens.spacingMd, bottom = Dimens.spacingMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingMd)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.spacingMd),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)
                ) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Total spent",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "${formatAmount(total)} tomans",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Text(
                text = "Expenses",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (group.expenses.isEmpty()) {
                Text(
                    text = "No expenses yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing)) {
                    group.expenses.forEach { expense ->
                        ExpenseCard(
                            expense = expense,
                            payerName = memberNames[expense.paidById] ?: "Unknown"
                        )
                    }
                }
            }

            Text(
                text = "Who pays whom",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Payments that settle all balances.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (transfers.isEmpty()) {
                Text(
                    text = if (group.expenses.isEmpty()) {
                        "No payments to settle."
                    } else {
                        "No payments to settle. Everyone is settled up."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing)) {
                    transfers.forEach { transfer ->
                        val fromName = memberNames[transfer.fromId] ?: "Unknown"
                        val toName = memberNames[transfer.toId] ?: "Unknown"
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(Dimens.spacingMd),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$fromName pays $toName",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${formatAmount(transfer.amount)} tomans",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        PrimaryButton(
            text = "Add expense",
            onClick = onAddExpense,
            modifier = Modifier.fillMaxWidth()
        )
        Box(modifier = Modifier.height(Dimens.ScreenPadding))
    }
}

@Composable
private fun ExpenseCard(
    expense: Expense,
    payerName: String
) {
    val participantCount = expense.participantIds.size
    val participantLabel = if (participantCount == 1) "participant" else "participants"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(Dimens.spacingMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = expense.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${formatAmount(expense.amount)} tomans",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Paid by $payerName · $participantCount $participantLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FieldWithError(
    error: String?,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacingXs)) {
        content()
        if (error != null) {
            ErrorText(error)
        }
    }
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(start = Dimens.spacingMd)
    )
}

private fun formatAmount(amount: Long): String =
    NumberFormat.getIntegerInstance(Locale.US).format(amount)

@Preview(name = "Add expense form")
@Composable
private fun AddExpensePreview() {
    ExpenseSplitTheme {
        AddExpenseContent(
            group = Group(
                id = "1",
                name = "Northern trip",
                members = listOf(
                    Member(id = "1", name = "Sara"),
                    Member(id = "2", name = "Ali"),
                    Member(id = "3", name = "Nima")
                ),
                expenses = emptyList()
            ),
            onSaved = {}
        )
    }
}

@Preview(name = "Receipt")
@Composable
private fun ReceiptPreview() {
    ExpenseSplitTheme {
        ReceiptContent(
            group = Group(
                id = "1",
                name = "Northern trip",
                members = listOf(
                    Member(id = "1", name = "Sara"),
                    Member(id = "2", name = "Ali"),
                    Member(id = "3", name = "Nima")
                ),
                expenses = listOf(
                    Expense(
                        id = "e1",
                        title = "Taxi fare",
                        amount = 90_000,
                        paidById = "1",
                        participantIds = listOf("1", "2", "3")
                    )
                )
            ),
            onAddExpense = {}
        )
    }
}
