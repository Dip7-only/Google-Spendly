package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.model.CalendarEventType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.components.TransactionRow
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState
import java.time.LocalDate

@Composable
fun CalendarScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onShiftMonth: (Long) -> Unit,
    onAddOnDate: (Long) -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val currency = state.settings.currency
    val month = state.selectedCalendarMonth
    val todayEpoch = DateUtils.todayEpochDay()

    var selectedEpochDay by remember(month) {
        val defaultDate = if (month == java.time.YearMonth.now()) todayEpoch else month.atDay(1).toEpochDay()
        mutableLongStateOf(defaultDate)
    }

    val selectedDayOverview = state.calendarDayMap[selectedEpochDay]
    val firstDayOfMonth = month.atDay(1)
    val startOffset = (firstDayOfMonth.dayOfWeek.value % 7) // Sunday = 0
    val daysInMonth = month.lengthOfMonth()
    val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7
    val weeksCount = totalCells / 7

    val monthIncome = state.calendarDayMap.values.sumOf { it.incomeMinor }
    val monthExpense = state.calendarDayMap.values.sumOf { it.expenseMinor }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("calendar_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("calendar_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Expense Calendar",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onShiftMonth(-1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = DateUtils.formatShortMonth(month),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { onShiftMonth(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                    }
                }
            }
        }

        // Month summary strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpendlyCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                    Text("Month Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = MoneyFormatter.format(monthIncome, currency),
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        fontWeight = FontWeight.Bold,
                        color = spendlyColors.income
                    )
                }
                SpendlyCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                    Text("Month Expense", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = MoneyFormatter.format(monthExpense, currency),
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        fontWeight = FontWeight.Bold,
                        color = spendlyColors.expense
                    )
                }
            }
        }

        // Calendar Grid Card
        item {
            SpendlyCard(contentPadding = PaddingValues(12.dp)) {
                val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdays.forEach { dayLabel ->
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                for (week in 0 until weeksCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (col in 0..6) {
                            val cellIndex = week * 7 + col
                            val dayNum = cellIndex - startOffset + 1
                            if (dayNum in 1..daysInMonth) {
                                val epoch = month.atDay(dayNum).toEpochDay()
                                val dayInfo = state.calendarDayMap[epoch]
                                val isSelected = epoch == selectedEpochDay
                                val isToday = epoch == todayEpoch

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        isToday -> spendlyColors.goldContainer
                                        else -> Color.Transparent
                                    },
                                    border = when {
                                        isSelected -> BorderStroke(1.dp, spendlyColors.primaryGreen)
                                        isToday -> BorderStroke(1.dp, spendlyColors.goldBorder)
                                        else -> null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.95f)
                                        .clickable { selectedEpochDay = epoch }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(3.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            if ((dayInfo?.incomeMinor ?: 0L) > 0L) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(spendlyColors.income)
                                                )
                                            }
                                            if ((dayInfo?.expenseMinor ?: 0L) > 0L) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(spendlyColors.expense)
                                                )
                                            }
                                            if (dayInfo?.scheduledEvents?.isNotEmpty() == true) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(spendlyColors.gold)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(0.95f))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    LegendDot("Income", spendlyColors.income)
                    LegendDot("Expense", spendlyColors.expense)
                    LegendDot("EMI / Bill / Due", spendlyColors.gold)
                }
            }
        }

        // Selected Day Header + Quick Add
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = DateUtils.formatEpochDay(selectedEpochDay),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val exp = selectedDayOverview?.expenseMinor ?: 0L
                    val inc = selectedDayOverview?.incomeMinor ?: 0L
                    Text(
                        text = if (exp == 0L && inc == 0L) "No-Spend Day" else "+${MoneyFormatter.format(inc, currency)}  •  -${MoneyFormatter.format(exp, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (exp == 0L) spendlyColors.income else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SpendlyGradientButton(
                    text = "Add Entry",
                    icon = Icons.Rounded.Add,
                    onClick = { onAddOnDate(selectedEpochDay) },
                    modifier = Modifier
                        .width(148.dp)
                        .testTag("calendar_add_on_date_button")
                )
            }
        }

        // Scheduled Due Events on selected date
        val scheduled = selectedDayOverview?.scheduledEvents.orEmpty()
        if (scheduled.isNotEmpty()) {
            item {
                Text(
                    text = "Scheduled Due Dates",
                    style = MaterialTheme.typography.labelLarge,
                    color = spendlyColors.gold
                )
            }
            items(scheduled, key = { it.id }) { ev ->
                SpendlyCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.EventNote, contentDescription = null, tint = spendlyColors.gold)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${ev.type.label}${if (ev.subtitle.isNotBlank()) " • ${ev.subtitle}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = MoneyFormatter.format(ev.amountMinor, currency),
                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = spendlyColors.gold
                        )
                    }
                }
            }
        }

        // Transactions on selected date
        val dayTxs = selectedDayOverview?.transactions.orEmpty()
        if (dayTxs.isEmpty() && scheduled.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "No Activity on ${LocalDate.ofEpochDay(selectedEpochDay).dayOfMonth} ${DateUtils.formatShortMonth(month)}",
                    subtitle = "Great job keeping a no-spend day, or tap Add Entry to record a transaction on this date."
                )
            }
        } else if (dayTxs.isNotEmpty()) {
            item {
                SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    dayTxs.forEach { item ->
                        TransactionRow(
                            item = item,
                            currency = currency,
                            showMemberBadge = state.members.size > 1,
                            onClick = { onEditTransaction(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
